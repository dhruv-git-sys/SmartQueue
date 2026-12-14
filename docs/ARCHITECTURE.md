# Architecture

Clients enter through a Spring Cloud Gateway Server WebFlux application. Spring Security validates JWTs before application routes. A correlation filter applies `X-Correlation-ID`; a reactive Redis filter atomically consumes quota in a route/client token bucket; configured routes forward to independent order and product services. A metrics filter records response counts and downstream latency. The adaptive controller publishes route rates to Redis under a short leader lease. Prometheus scrapes Actuator endpoints, Grafana reads Prometheus, and the dashboard calls the gateway through its same-origin reverse proxy.

The request path is non-blocking in the gateway. Backend samples use Spring MVC and local in-memory data to keep the demo approachable. The adaptive leader lease is best-effort and is not a fencing-token consensus protocol. Redis is the shared source for quota state and route limit values.

## Dependency baseline

Java 21, Spring Boot 4.0.10, Spring Cloud 2025.1.5, Spring Cloud Gateway 5.0.5, Redis 7.4.2, Resilience4j 2.4.0, Node 22.12.0, React 18.3.1. Boot and Cloud versions are pinned in the root Maven POM; frontend versions are pinned in `dashboard/package.json` and lockfile; container images are pinned by tag.

## Failure boundaries

- Redis quota errors: fail closed with 503 by default.
- Downstream connection/timeout: handled by route circuit breaker and standardized gateway errors.
- Dashboard API disconnection: visible error state and retry.
- Redis data is persistent in Compose; service sample data is ephemeral.
