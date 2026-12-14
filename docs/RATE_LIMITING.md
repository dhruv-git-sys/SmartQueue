# Distributed token bucket

The limiter is an atomic Redis Lua script, not a process-local or Spring Cloud built-in limiter. For each route and authenticated `sub`, the hash stores fractional tokens and the last Redis server timestamp. The script reads `TIME`, computes `min(capacity, oldTokens + elapsedMs * refillRate / 1000)`, consumes one token only when at least one is available, and sets a TTL at least three full-refill intervals (with a 60-second floor). Expired identities therefore leave bounded state.

The key includes a route and sanitized identity. Sanitization can theoretically collide; replace it with a stable cryptographic digest before handling arbitrary external subjects at scale. A production version should also ensure per-route capacity/refill settings are versioned and validated centrally.

The response includes `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and on 429 `Retry-After`. `RATE_FAIL_OPEN=false` is the safe default; Redis faults return 503. Fixed mode uses configured base rate; adaptive mode reads a shared per-route refill rate. Bucket capacity (burst) remains independently configurable.

Redis `TIME` avoids gateway wall-clock skew. Lua serializes concurrent updates on the Redis primary, so concurrent replicas cannot double-spend a token. Redis failover semantics depend on Redis persistence/replication guarantees; the included single instance is not HA.
