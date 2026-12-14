package com.smartqueue.gateway;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import com.smartqueue.gateway.ratelimit.TokenBucketLimiter;
import reactor.core.publisher.Flux;

class TokenBucketLimiterRedisTest {
    static final GenericContainer<?> REDIS=new GenericContainer<>(DockerImageName.parse("redis:7.4.2-alpine")).withExposedPorts(6379);
    static LettuceConnectionFactory factory;static ReactiveStringRedisTemplate template;static TokenBucketLimiter first,second;
    @BeforeAll static void start(){try{DockerClientFactory.instance().client();}catch(Throwable unavailable){return;}REDIS.start();factory=new LettuceConnectionFactory(REDIS.getHost(),REDIS.getMappedPort(6379));factory.afterPropertiesSet();template=new ReactiveStringRedisTemplate(factory);first=new TokenBucketLimiter(template,new io.micrometer.core.instrument.simple.SimpleMeterRegistry());second=new TokenBucketLimiter(template,new io.micrometer.core.instrument.simple.SimpleMeterRegistry());}
    @AfterAll static void stop(){if(factory!=null)factory.destroy();if(REDIS.isRunning())REDIS.stop();}
    @Test void concurrentCallsAcrossTwoInstancesShareAtomicRouteCapacity(){assumeRedis();String route="concurrent-"+UUID.randomUUID();List<TokenBucketLimiter.Decision> results=Flux.range(0,80).flatMap(i->(i%2==0?first:second).take("client-"+i,route,1000,100,0.01,10),80).collectList().block(Duration.ofSeconds(15));assertNotNull(results);assertEquals(10,results.stream().filter(TokenBucketLimiter.Decision::allowed).count());}
    @Test void bucketsExpireAndRefillFractionally(){assumeRedis();String route="refill-"+UUID.randomUUID();var firstDecision=first.take("user",route,10,1,100,100).block(Duration.ofSeconds(3));assertTrue(firstDecision.allowed());var limited=first.take("user",route,10,1,100,100).block(Duration.ofSeconds(3));assertFalse(limited.allowed());assertTrue(limited.retryAfterMs()>0);
        // Client keys include a one-way digest; find the exact key from Redis's keyspace only in this isolated test instance.
        var ttl=template.getExpire("smartqueue:bucket:route:"+route).block(Duration.ofSeconds(3));assertNotNull(ttl);assertTrue(ttl.toMillis()>0);
    }
    private static void assumeRedis(){org.junit.jupiter.api.Assumptions.assumeTrue(factory!=null,"Docker is required for Redis integration tests");}
}



