package com.smartqueue.gateway.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import java.time.Duration;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class CircuitBreakerFilter implements GlobalFilter, Ordered {
    private final CircuitBreaker orders;
    private final CircuitBreaker products;
    public CircuitBreakerFilter(CircuitBreakerRegistry registry) {
        orders = registry.circuitBreaker("orders");
        products = registry.circuitBreaker("products");
    }
    @Override public int getOrder() { return -10; }
    @Override public Mono<Void> filter(ServerWebExchange ex, GatewayFilterChain chain) {
        String path = ex.getRequest().getURI().getPath();
        CircuitBreaker breaker = path.startsWith("/api/orders") ? orders : products;
        return Mono.defer(() -> chain.filter(ex)
                .timeout(Duration.ofMillis(2500))
                .flatMap(ignored -> {
                    var status = ex.getResponse().getStatusCode();
                    return status != null && status.is5xxServerError()
                            ? Mono.<Void>error(new UpstreamFailure("downstream status " + status.value()))
                            : Mono.<Void>empty();
                }))
                .transformDeferred(CircuitBreakerOperator.of(breaker))
                .onErrorResume(error -> {
                    if (ex.getResponse().isCommitted()) return Mono.empty();
                    ex.getResponse().setStatusCode(error instanceof java.util.concurrent.TimeoutException
                            ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.SERVICE_UNAVAILABLE);
                    ex.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    byte[] body = "{\"error\":\"upstream_unavailable\",\"message\":\"Downstream service temporarily unavailable\"}"
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    return ex.getResponse().writeWith(Mono.just(ex.getResponse().bufferFactory().wrap(body)));
                });
    }
    private static final class UpstreamFailure extends RuntimeException {
        UpstreamFailure(String message) { super(message); }
    }
}

