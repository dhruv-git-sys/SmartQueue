# Deployment

## Compose

Copy `.env.example` to `.env` and replace development secrets, then run `docker compose up --build -d`. Check `docker compose ps` and `docker compose logs -f gateway`; stop with `docker compose down`. `docker compose down -v` removes persisted data.

To exercise multiple gateways behind the Nginx proxy, run `docker compose up --build --scale gateway=3 -d`. Redis shares the route and client buckets across replicas. For development traffic injection, set `ORDER_PROFILES=dev` and a non-empty `SIMULATION_TOKEN` in `.env`; the injection controller is absent outside the `dev` profile.

## Kubernetes

Build the gateway, order-service, product-service and dashboard images using their Dockerfiles from the repository root. For kind, create a cluster and load all four images with `kind load docker-image`. Replace the `stringData` secret values in `infrastructure/kubernetes/config.yaml` before applying. Run `kubectl apply -k infrastructure/kubernetes`, `kubectl -n smartqueue get pods`, then port-forward the gateway. HPA needs Metrics Server. Port-forward `service/dashboard` 3001, `service/prometheus` 9090 and `service/grafana` 3000 for UI access. The Redis Deployment is a single replica for a local demonstration; it is not HA or production-grade. The manifests include PVCs; production still needs Redis HA, backups, PodDisruptionBudgets, NetworkPolicies, ingress TLS and managed secret handling.

Kubernetes manifests are templates and still require validation in the target cluster/version. No cluster was available during authoring.

