# Security model and limitations

The gateway is a reactive OAuth2 resource server validating HS256 signature, expiry, issuer and audience. The JWT `sub` is the quota identity; `roles` maps to `ROLE_USER` and `ROLE_ADMIN`. Admin endpoints require ADMIN. Secret values come from environment variables or Kubernetes Secret, and `.env` is ignored by git. The dev token script is local-only and must never be used with production credentials.

Compose exposes the gateway, dashboard, Prometheus and Grafana ports on the host. Redis and backend services are internal only. Change all development credentials before use on a shared machine. Limit CORS to the dashboard origin if direct browser calls are enabled; the shipped dashboard uses a same-origin proxy.

This sample has no key rotation/JWKS validation, account login, revocation, audit store, abuse detection, TLS termination, or security certification. Admin configuration is not persisted as an auditable control plane. Configure a real identity provider, TLS, network policy, secret manager and threat model before production use.
