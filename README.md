# SmartQueue

SmartQueue is a reactive API gateway portfolio project that combines Redis-backed distributed token buckets with route-level feedback controls. It demonstrates traffic shaping, JWT identity, backend routing, service instrumentation and local deployment patterns. It is a learning/demo implementation and has not been security certified.

## Architecture

```mermaid
flowchart LR
  Browser[React dashboard] -->|same-origin API / JWT| Gateway[Spring Cloud Gateway WebFlux]
  Client[API clients] --> Gateway
  Gateway -->|atomic Lua token bucket| Redis[(Redis)]
  Gateway --> Orders[Order service]
  Gateway --> Products[Product service]
  Gateway --> Prom[Prometheus]
  Prom --> Grafana[Grafana]
  Gateway -. shared adaptive caps .-> Redis
```

## Stack

Java 21; Spring Boot 4.0.10; Spring Cloud 2025.1.5 / Gateway 5.0.5; Reactor Netty; Redis 7.4.2; Spring Security JWT; Resilience4j 2.4; Micrometer; React 18, TypeScript, Vite, Tailwind; Prometheus and Grafana; Docker Compose; Kubernetes; k6.
Spring's compatibility matrix maps Cloud 2025.1.x to Boot 4.0.x and 4.1.x. Java 21 is supported by the Boot 4 line. See the [Spring Cloud compatibility table](https://spring.io/projects/spring-cloud/) and [Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html).

## Quick start

Prerequisites: Java 21, Docker Desktop with Linux containers, and Docker Compose v2. From this directory:

```powershell
Copy-Item .env.example .env
# Replace development secrets before sharing the machine or exposing ports.
docker compose up --build -d
docker compose ps
docker compose logs -f gateway
```

URLs: dashboard http://localhost:3001, API gateway http://localhost:8080, Prometheus http://localhost:9090, Grafana http://localhost:3000. Redis and the services stay on the internal Compose network. Stop using `docker compose down`; add `-v` only when intentionally deleting persisted Redis/monitoring data.

### Local Java development

```powershell
$env:JAVA_HOME = '<Java 21 installation>'
./mvnw.cmd -s maven-settings.xml test
cd dashboard
npm ci
npm run dev
```
The Vite dev server proxies `/api` and `/actuator` to port 8080. The local `maven-settings.xml` keeps Maven artifacts under `.m2repo` and is ignored because it contains a machine-specific path; create it for your machine if needed, or use your normal Maven user settings.

## Authentication

Protected API requests require an HS256 bearer JWT with `iss=smartqueue`, audience `smartqueue-api`, an expiration, `sub` client identity, and `roles` containing `USER` or `ADMIN`. Development-only token generation is available through `scripts/dev-token.mjs`; only use the local development secret. Production deployments should use an external issuer and managed asymmetric keys, rotate secrets, and restrict network paths. Admin APIs require `ROLE_ADMIN`. Health and Prometheus scrape endpoints are public in this demo.

```powershell
node scripts/dev-token.mjs --role ADMIN --subject local-admin
curl.exe -H "Authorization: Bearer <token>" http://localhost:8080/api/orders
```

## API

- `GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders`
- `GET /api/products`, `GET /api/products/{id}`
- `GET /api/status`, `GET /api/metrics/limits`
- Admin: `PUT /api/admin/mode` (`{"mode":"FIXED"}` or `{"mode":"ADAPTIVE"}`), `PUT /api/admin/limits/{orders|products}` (`{"limit":100}`)
- Health: `/actuator/health`, `/actuator/health/readiness`; metrics: `/actuator/prometheus`

Full detail: [docs/API.md](docs/API.md).

## Rate limiting and adaptive controls

Each `(route, subject)` owns a Redis hash. A Lua script gets time from Redis `TIME`, refills fractionally, consumes one token atomically, and refreshes a bounded TTL. Redis outages default to fail closed (`503`); set `RATE_FAIL_OPEN=true` only for an explicitly accepted availability trade-off. See [docs/RATE_LIMITING.md](docs/RATE_LIMITING.md).

The adaptive control loop uses rolling downstream observations and backend readiness checks, with a short Redis lease so one replica publishes the shared route cap at a time. The AIMD algorithm and current implementation limits are documented in [docs/ADAPTIVE_CONTROLLER.md](docs/ADAPTIVE_CONTROLLER.md). `FIXED` mode uses the operator configured route cap but still enforces each client's token bucket.

## Observability

Prometheus scrapes gateway and service actuator endpoints. Grafana is provisioned with a Prometheus data source and dashboard. Metric labels are restricted to route/status; raw identities and request paths are not labels. The dashboard renders gateway status, shared route caps and history obtained from authenticated backend APIs; detailed traffic charts are in Grafana.

## Tests and benchmarks

`./mvnw.cmd -s maven-settings.xml test` runs JVM tests. The Redis integration test uses Testcontainers and is skipped automatically without Docker. `cd dashboard; npm ci; npm run lint; npm run build` verifies the frontend. After starting Compose, `./scripts/smoke.ps1` checks health, JWT rejection, roles, routing, rate limiting and headers. k6 scripts are under `benchmarks/`; do not interpret any expected-threshold settings as measured results. Record machine, versions, command, duration and output in `docs/BENCHMARKS.md` before reporting performance.

## Kubernetes

Build and load `smartqueue/gateway:1.0.0`, `smartqueue/order-service:1.0.0`, and `smartqueue/product-service:1.0.0`, set the secret template values, then `kubectl apply -k infrastructure/kubernetes`. For kind, build images locally and use `kind load docker-image`. This local example uses one Redis pod; it is not a highly available production Redis cluster. HPA needs Metrics Server.

## Limitations

This repository is a demonstrator, not a production-certified gateway. Authentication uses a local HMAC secret; service injection is a development feature; Redis is a single point of failure in the included local deployments; adaptive control is intentionally small and needs workload-specific tuning. Benchmarks and Docker/Kubernetes runtime outcomes are recorded only after execution. See [docs/PROJECT_STATUS.md](docs/PROJECT_STATUS.md).


