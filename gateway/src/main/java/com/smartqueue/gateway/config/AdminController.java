package com.smartqueue.gateway.config;

import com.smartqueue.gateway.adaptive.DownstreamTelemetry;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@RestController @RequestMapping("/api")
public class AdminController {
    private final ReactiveStringRedisTemplate redis;private final DownstreamTelemetry telemetry;private final MeterRegistry meters;private final CircuitBreakerRegistry breakers;private final WebClient client;
    @Value("${ORDER_SERVICE_URL:http://localhost:8081}") private String ordersUrl;@Value("${PRODUCT_SERVICE_URL:http://localhost:8082}") private String productsUrl;
    public AdminController(ReactiveStringRedisTemplate redis,DownstreamTelemetry telemetry,MeterRegistry meters,CircuitBreakerRegistry breakers,WebClient.Builder builder){this.redis=redis;this.telemetry=telemetry;this.meters=meters;this.breakers=breakers;this.client=builder.build();}
    @GetMapping("/status") public Mono<Map<String,Object>> status(){return Mono.just(Map.of("status","UP","service","smartqueue-gateway","mode",System.getenv().getOrDefault("RATE_MODE","ADAPTIVE")));}
    @GetMapping("/metrics/limits") public Mono<Map<String,String>> limits(){return redis.opsForValue().get("smartqueue:mode").defaultIfEmpty(System.getenv().getOrDefault("RATE_MODE","ADAPTIVE")).flatMap(mode->redis.opsForValue().multiGet(mode.equals("FIXED")?List.of("smartqueue:fixed:orders","smartqueue:fixed:products"):List.of("smartqueue:adaptive:orders","smartqueue:adaptive:products")).map(v->Map.of("orders",v.get(0)==null?"100":v.get(0),"products",v.get(1)==null?"100":v.get(1),"mode",mode)));}
    @GetMapping("/metrics/summary") public Mono<Map<String,Object>> summary(){long since=System.currentTimeMillis()-30_000;return Mono.zip(telemetry.snapshot("orders",since),telemetry.snapshot("products",since)).map(t->{var o=t.getT1();var p=t.getT2();return Map.<String,Object>of("requestsPerSecond",o.requestsPerSecond()+p.requestsPerSecond(),"p50Ms",Math.max(o.p50Ms(),p.p50Ms()),"p95Ms",Math.max(o.p95Ms(),p.p95Ms()),"p99Ms",Math.max(o.p99Ms(),p.p99Ms()),"accepted",counter("smartqueue.accepted"),"rateLimited",counter("smartqueue.rate_limited"),"upstreamFailures",counter("smartqueue.downstream.errors"),"ordersSamples",o.samples(),"productsSamples",p.samples());});}
    private double counter(String name){return meters.getMeters().stream().filter(m->m.getId().getName().equals(name)).filter(io.micrometer.core.instrument.Counter.class::isInstance).map(io.micrometer.core.instrument.Counter.class::cast).mapToDouble(io.micrometer.core.instrument.Counter::count).sum();}
    @GetMapping("/health/services") public Mono<Map<String,Object>> health(){return Mono.zip(check(ordersUrl),check(productsUrl)).map(t->Map.of("gateway","UP","orders",t.getT1(),"products",t.getT2(),"circuits",Map.of("orders",breakers.circuitBreaker("orders").getState().name(),"products",breakers.circuitBreaker("products").getState().name())));}
    private Mono<String> check(String url){return client.get().uri(url+"/actuator/health/readiness").retrieve().bodyToMono(Map.class).timeout(Duration.ofSeconds(2)).map(m->String.valueOf(m.getOrDefault("status","UNKNOWN"))).onErrorReturn("DOWN");}
    @GetMapping("/admin/events") public Mono<List<String>> events(){return redis.opsForList().range("smartqueue:adaptive:events",0,99).collectList();}
    @PutMapping("/admin/mode") public Mono<Map<String,String>> mode(@RequestBody Map<String,String> body){String m=body.getOrDefault("mode","ADAPTIVE").toUpperCase();if(!m.equals("FIXED")&&!m.equals("ADAPTIVE"))return Mono.error(new IllegalArgumentException("mode must be FIXED or ADAPTIVE"));return redis.opsForValue().set("smartqueue:mode",m).thenReturn(Map.of("mode",m));}
    @PutMapping("/admin/limits/{route}") public Mono<Map<String,String>> setLimit(@PathVariable("route") String route,@RequestBody Map<String,Integer> body){if(!route.matches("orders|products"))return Mono.error(new IllegalArgumentException("unknown route"));int n=body.getOrDefault("limit",10);if(n<1||n>10000)return Mono.error(new IllegalArgumentException("limit out of range"));return redis.opsForValue().set("smartqueue:adaptive:"+route,Integer.toString(n)).then(redis.opsForValue().set("smartqueue:fixed:"+route,Integer.toString(n))).thenReturn(Map.of("route",route,"limit",Integer.toString(n)));}
}


