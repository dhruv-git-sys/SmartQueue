# Benchmark methodology and results

No benchmark has been executed in this workspace yet. Docker Desktop's Linux engine was unavailable at implementation time, so no performance figures are reported.

Use the k6 scripts in `benchmarks/` against the same machine, backend, route limits, client mix, duration and VU profile for FIXED and ADAPTIVE runs. Warm up before collecting samples. Export the complete k6 JSON and record CPU/RAM, OS, Java/container versions, Redis persistence, number of gateway replicas, rate settings, run duration and exact commands. Compare accepted request latency separately from 429 latency; do not count fast rejection as improved service latency. Report throughput, p50/p95/p99, accepted rate, 429 fraction, upstream failures, recovery time and resource use.

| Run | Status | Notes |
| --- | --- | --- |
| Local baseline | Not run | Docker daemon unavailable |
| Sustained/spike/degradation/recovery | Not run | Requires running stack |
| Multi-replica comparison | Not run | Requires Docker/Kubernetes runtime |
