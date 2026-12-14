package com.smartqueue.gateway.adaptive;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class DownstreamTelemetry {
    private final ReactiveStringRedisTemplate redis; private final MeterRegistry meters;private final java.util.Map<String,java.util.concurrent.atomic.AtomicInteger> limits=new java.util.concurrent.ConcurrentHashMap<>();
    public DownstreamTelemetry(ReactiveStringRedisTemplate redis,MeterRegistry meters){this.redis=redis;this.meters=meters;for(String route:List.of("orders","products")){var value=new java.util.concurrent.atomic.AtomicInteger(100);limits.put(route,value);meters.gauge("smartqueue.adaptive.limit",java.util.List.of(io.micrometer.core.instrument.Tag.of("route",route)),value);}}
    public void setLimit(String route,int limit){this.limits.computeIfAbsent(route,k->new java.util.concurrent.atomic.AtomicInteger()).set(limit);}
    public void record(String route,long latencyMs,int status,boolean timeout){long now=System.currentTimeMillis();String key=key(route);String value=UUID.randomUUID()+":"+latencyMs+":"+status+":"+(timeout?1:0);
        redis.opsForZSet().add(key,value,now).then(redis.opsForZSet().removeRangeByScore(key,Range.closed(Double.NEGATIVE_INFINITY,(double)(now-30_000))))
                .then(redis.opsForZSet().removeRange(key,Range.closed(0L,-5001L))).then(redis.expire(key,Duration.ofMinutes(2)))
                .doOnError(e->meters.counter("smartqueue.redis.failures","operation","telemetry").increment()).subscribe();
        meters.counter("smartqueue.downstream.requests","route",route).increment();meters.timer("smartqueue.downstream.latency","route",route).record(latencyMs,TimeUnit.MILLISECONDS);
        if(status>=500||timeout)meters.counter("smartqueue.downstream.errors","route",route).increment();if(timeout)meters.counter("smartqueue.downstream.timeouts","route",route).increment();
    }
    public Mono<Snapshot> snapshot(String route,long since){return redis.opsForZSet().rangeByScore(key(route),Range.closed((double)since,Double.POSITIVE_INFINITY)).collectList().map(this::summarize);}
    private Snapshot summarize(List<String> rows){if(rows.isEmpty())return new Snapshot(0,0,0,0,0,0,0);List<Long> latency=rows.stream().map(s->Long.parseLong(s.split(":",4)[1])).sorted().toList();long failures=0,timeouts=0;
        for(String row:rows){String[] v=row.split(":",4);int status=Integer.parseInt(v[2]);if(status>=500)failures++;if("1".equals(v[3]))timeouts++;}
        long p50=latency.get(Math.max(0,(int)Math.ceil(latency.size()*.50)-1));long p95=latency.get(Math.max(0,(int)Math.ceil(latency.size()*.95)-1));long p99=latency.get(Math.max(0,(int)Math.ceil(latency.size()*.99)-1));
        return new Snapshot(rows.size(),p50,p95,p99,(double)failures/rows.size(),(double)timeouts/rows.size(),(double)rows.size()/30.0);
    }
    private String key(String route){return "smartqueue:telemetry:"+route;}
    public record Snapshot(int samples,long p50Ms,long p95Ms,long p99Ms,double errorRate,double timeoutRate,double requestsPerSecond){}
}


