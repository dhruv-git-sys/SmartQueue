package com.smartqueue.gateway.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class TokenBucketLimiter {
    private static final String LUA = "local t=redis.call('TIME'); local now=t[1]*1000+math.floor(t[2]/1000); "
            + "local function refill(key,rate,cap) local old=redis.call('HMGET',key,'tokens','at'); local tokens=tonumber(old[1]) or cap; local at=tonumber(old[2]) or now; "
            + "tokens=math.min(cap,tokens+math.max(0,now-at)*rate/1000); return tokens end; "
            + "local cr=tonumber(ARGV[1]); local cc=tonumber(ARGV[2]); local rr=tonumber(ARGV[3]); local rc=tonumber(ARGV[4]); local ttl=tonumber(ARGV[5]); "
            + "local ct=refill(KEYS[1],cr,cc); local rt=refill(KEYS[2],rr,rc); local allowed=0; if ct>=1 and rt>=1 then allowed=1; ct=ct-1; rt=rt-1 end; "
            + "redis.call('HSET',KEYS[1],'tokens',ct,'at',now); redis.call('PEXPIRE',KEYS[1],ttl); redis.call('HSET',KEYS[2],'tokens',rt,'at',now); redis.call('PEXPIRE',KEYS[2],ttl); "
            + "local cw=0; if allowed==0 and ct<1 and cr>0 then cw=math.ceil((1-ct)/cr*1000) end; local rw=0; if allowed==0 and rt<1 and rr>0 then rw=math.ceil((1-rt)/rr*1000) end; "
            + "return {allowed,math.floor(ct),math.floor(rt),math.max(cw,rw)}";
    private final ReactiveStringRedisTemplate redis;private final MeterRegistry meters;
    private final RedisScript<List> script=RedisScript.of(LUA,List.class);
    public TokenBucketLimiter(ReactiveStringRedisTemplate redis,MeterRegistry meters){this.redis=redis;this.meters=meters;}
    public Mono<Decision> take(String client,String route,double clientRate,int clientCapacity,double routeRate,int routeCapacity){
        String digest=sha256(client);String clientKey="smartqueue:bucket:client:"+route+":"+digest;String routeKey="smartqueue:bucket:route:"+route;
        long ttl=Math.max(60_000,(long)Math.ceil(Math.max(clientCapacity/clientRate,routeCapacity/routeRate)*3_000));
        return redis.execute(script,List.of(clientKey,routeKey),Double.toString(clientRate),Integer.toString(clientCapacity),Double.toString(routeRate),Integer.toString(routeCapacity),Long.toString(ttl))
                .next().map(v->new Decision(((Number)v.get(0)).longValue()==1,((Number)v.get(1)).longValue(),((Number)v.get(2)).longValue(),((Number)v.get(3)).longValue(),routeRate));
    }
    private static String sha256(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    public record Decision(boolean allowed,long clientRemaining,long routeRemaining,long retryAfterMs,double routeRate) {}
}


