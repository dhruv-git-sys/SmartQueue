package com.smartqueue.gateway.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ResilienceConfiguration {
    @Bean CircuitBreakerRegistry circuitBreakerRegistry(MeterRegistry meters) {
        CircuitBreakerConfig config=CircuitBreakerConfig.custom().slidingWindowSize(20).minimumNumberOfCalls(10)
                .failureRateThreshold(50).waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3).automaticTransitionFromOpenToHalfOpenEnabled(true).build();
        CircuitBreakerRegistry registry=CircuitBreakerRegistry.of(config);
        for(String route:List.of("orders","products")){CircuitBreaker breaker=registry.circuitBreaker(route);
            Gauge.builder("smartqueue.circuit.state",breaker,b->switch(b.getState()){case CLOSED->0;case OPEN->1;case HALF_OPEN->2;default->3;}).tag("route",route).register(meters);
            Gauge.builder("smartqueue.circuit.open",breaker,b->b.getState()==CircuitBreaker.State.OPEN?1:0).tag("route",route).register(meters);
        }
        return registry;
    }
}
