# Adaptive controller

SmartQueue uses route-level additive increase/multiplicative decrease (AIMD) caps. It observes actual downstream requests recorded by the gateway and checks each backend's readiness endpoint. Gateway-generated 429 responses are excluded from downstream observations.

## Measurements and decision loop

The gateway records route-tagged downstream outcomes into a Redis sorted set with timestamps. The rolling controller window is 30 seconds and the set is bounded to the most recent 5,000 observations. It derives throughput, latency percentiles, 5xx/timeout/error rates, and service health. A minimum of 20 samples is required before a decision. The controller runs on a short schedule and obtains a Redis lease before publishing a decision, so replicas read the same route cap.

When latency/error/health signals cross configured pressure thresholds, the route cap is multiplied by 0.7 down to a minimum of 5. After three healthy observations and the 15-second cooldown, the cap recovers additively by 5 up to 100. This is intentionally a simple, inspectable AIMD policy; its thresholds and bounds are configurable. Decisions and reasons are retained in a bounded Redis event list and exposed through metrics/logs and the admin dashboard API.

## Fixed mode and quota composition

`FIXED` mode reads the operator configured route cap. `ADAPTIVE` mode reads the shared controller cap. In both modes, the atomic Lua script consumes from the authenticated client's route bucket and the shared route bucket in one Redis operation. An administrator's route cap update initializes both values so switching modes is predictable.

## Limits and operational considerations

The Redis lease reduces duplicate updates but is not a formal consensus protocol and has no fencing token. Clocking for bucket refill comes from Redis `TIME`; controller outcome windows use gateway timestamps. A Redis outage follows the configured rate-limit fail-open/fail-closed policy, while controller writes are skipped and logged. The included local Redis deployment is a single instance. Validate thresholds with representative load and use managed/high-availability Redis and stronger leader coordination for production deployments.
