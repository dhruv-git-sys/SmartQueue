package com.smartqueue.gateway.adaptive;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class AdaptiveController {
    private static final Logger log=LoggerFactory.getLogger(AdaptiveController.class);
    private static final List<String> ROUTES=List.of("orders","products");
    private static final DefaultRedisScript<Long> RELEASE=new DefaultRedisScript<>("if redis.call('GET',KEYS[1])==ARGV[1] then return redis.call('DEL',KEYS[1]) else return 0 end",Long.class);
    private final ReactiveStringRedisTemplate redis;private final DownstreamTelemetry telemetry;private final WebClient webClient;
    @Value("${ORDER_SERVICE_URL:http://localhost:8081}") private String ordersUrl;
    @Value("${PRODUCT_SERVICE_URL:http://localhost:8082}") private String productsUrl;
    @Value("${smartqueue.adaptive.window-ms:30000}") private long windowMs;
    @Value("${smartqueue.adaptive.min-samples:20}") private int minSamples;
    @Value("${smartqueue.adaptive.target-p95-ms:400}") private long targetP95;
    @Value("${smartqueue.adaptive.error-threshold:0.05}") private double errorThreshold;
    @Value("${smartqueue.adaptive.minimum-rate:5}") private int minRate;
    @Value("${smartqueue.adaptive.maximum-rate:100}") private int maxRate;
    @Value("${smartqueue.adaptive.additive-step:5}") private int additiveStep;
    @Value("${smartqueue.adaptive.cooldown-ms:15000}") private long cooldownMs;
    public AdaptiveController(ReactiveStringRedisTemplate redis,DownstreamTelemetry telemetry,WebClient.Builder builder){this.redis=redis;this.telemetry=telemetry;this.webClient=builder.build();}

    @Scheduled(fixedDelayString="${smartqueue.adaptive.interval-ms:5000}")
    public void tick(){String owner=java.util.UUID.randomUUID().toString();String lease="smartqueue:controller:lease";
        Flux.fromIterable(ROUTES).flatMap(route->redis.opsForValue().get("smartqueue:adaptive:"+route).defaultIfEmpty(Integer.toString(maxRate)).doOnNext(value->telemetry.setLimit(route,Integer.parseInt(value)))).then()
                .then(redis.opsForValue().setIfAbsent(lease,owner,Duration.ofSeconds(4))).filter(Boolean::booleanValue)
                .flatMapMany(ignored->redis.opsForValue().get("smartqueue:mode").defaultIfEmpty(System.getenv().getOrDefault("RATE_MODE","ADAPTIVE"))
                        .filter("ADAPTIVE"::equals).flatMapMany(ignoredMode->Flux.fromIterable(ROUTES).concatMap(this::adjust)))
                .then(redis.execute(RELEASE,List.of(lease),owner).then())
                // If Redis is unavailable, a second Redis call here would itself fail and become
                // Reactor's dropped error. The lease has a short TTL, so let it expire safely.
                .onErrorResume(e->{log.warn("adaptive_tick_failed cause={}",e.getClass().getSimpleName());return Mono.empty();})
                .subscribe();
    }
    private Mono<Boolean> serviceHealthy(String route){String base=route.equals("orders")?ordersUrl:productsUrl;return webClient.get().uri(base+"/actuator/health/readiness").retrieve().bodyToMono(Map.class).timeout(Duration.ofSeconds(1)).map(body->"UP".equals(String.valueOf(body.get("status")))).onErrorReturn(false);}
    private Mono<Integer> adjust(String route){long now=System.currentTimeMillis();return serviceHealthy(route).flatMap(healthy->telemetry.snapshot(route,now-windowMs).flatMap(sample->{
        if(sample.samples()<minSamples&&healthy)return Mono.just(0);
        boolean pressure=!healthy||sample.p95Ms()>targetP95||sample.errorRate()>errorThreshold||sample.timeoutRate()>errorThreshold;
        String stableKey="smartqueue:adaptive:stable:"+route,timeKey="smartqueue:adaptive:last:"+route,limitKey="smartqueue:adaptive:"+route;
        Mono<Long> streak=pressure?redis.opsForValue().set(stableKey,"0",Duration.ofMinutes(2)).thenReturn(0L):redis.opsForValue().increment(stableKey);
        return streak.flatMap(count->redis.opsForValue().get(timeKey).defaultIfEmpty("0").flatMap(lastText->{long last=Long.parseLong(lastText);if(now-last<cooldownMs)return Mono.just(0);
            return redis.opsForValue().get(limitKey).defaultIfEmpty(Integer.toString(maxRate)).flatMap(currentText->{int current=Integer.parseInt(currentText);int next=current;String reason="";
                if(pressure){next=Math.max(minRate,(int)Math.floor(current*.7));reason=healthy?"downstream_pressure":"health_probe_failed";}else if(count>=3){next=Math.min(maxRate,current+additiveStep);reason="recovery";}
                if(next==current)return Mono.just(current);final int chosen=next;final String why=reason;
                return redis.opsForValue().set(limitKey,Integer.toString(chosen)).then(redis.opsForValue().set(timeKey,Long.toString(now)))
                        .then(redis.opsForValue().set(stableKey,"0",Duration.ofMinutes(2))).thenReturn(chosen)
                        .flatMap(value->redis.opsForList().leftPush("smartqueue:adaptive:events",String.format("{\"time\":%d,\"route\":\"%s\",\"previous\":%d,\"current\":%d,\"reason\":\"%s\",\"p95Ms\":%d,\"errorRate\":%.4f,\"timeoutRate\":%.4f,\"rps\":%.2f,\"samples\":%d}",now,route,current,chosen,why,sample.p95Ms(),sample.errorRate(),sample.timeoutRate(),sample.requestsPerSecond(),sample.samples())).then(redis.opsForList().trim("smartqueue:adaptive:events",0,99)).thenReturn(value))
                        .doOnSuccess(v->log.info("adaptive_decision route={} previous={} current={} reason={} p95_ms={} error_rate={} timeout_rate={} rps={} samples={}",route,current,chosen,why,sample.p95Ms(),sample.errorRate(),sample.timeoutRate(),sample.requestsPerSecond(),sample.samples()));
            });
        }));
    })).onErrorResume(e->{log.warn("adaptive_route_failed route={} cause={}",route,e.getClass().getSimpleName());return Mono.empty();});}
}

