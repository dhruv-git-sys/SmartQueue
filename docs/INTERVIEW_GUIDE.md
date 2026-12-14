# Interview guide

## Beginner: request path
A Spring Cloud Gateway route matches `/api/orders/**`, removes the public prefix, and forwards the request. Spring Security validates the bearer JWT; `sub` supplies stable client identity. A correlation filter threads a request ID through logs and responses.

## Intermediate: distributed bucket
The Lua script executes atomically on Redis. It reads Redis server time to avoid replica clock skew, refills fractional tokens, conditionally subtracts one and writes a TTL. Multiple gateway processes share the same hash and cannot consume the same token concurrently. Fail-closed behavior means Redis faults return 503.

## Advanced: adaptive control
AIMD reduces rate sharply under measured overload and restores it gradually. A distributed lease ensures one controller publishes at a time; Redis stores the shared route budget. Discuss the need for rolling histograms, minimum samples, cooldown, hysteresis, lease fencing and persistence semantics before using this demo in production.

## Trade-offs and likely questions
- Why Lua? Atomic read-modify-write with one Redis round trip.
- Why Redis time? Shared clock source prevents gateway skew.
- Why fail closed? A failed limiter must not silently become unlimited.
- Why route and client dimensions? Route health and tenant fairness are separate constraints.
- Why not retry POST? Retries can duplicate side effects without idempotency keys.
- What happens during Redis failover? Quota state can be lost depending on persistence/replication; deployment topology matters.
- Why avoid raw identities in metrics? They create privacy risk and unbounded cardinality.
- What improves the controller? True rolling windows, p95 histogram, timeout/health signals, cooldown, smoothing, config bounds, fencing and chaos tests.
