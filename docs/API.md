# API reference

All application calls accept and return JSON. Data paths require `Authorization: Bearer <JWT>`; claims require issuer `smartqueue`, audience `smartqueue-api`, `sub`, `exp`, and `roles`.

| Method | Path | Role | Description |
| --- | --- | --- | --- |
| GET | `/api/orders` | USER | List sample orders |
| GET | `/api/orders/{id}` | USER | Fetch order |
| POST | `/api/orders` | USER | Create sample order |
| GET | `/api/products` | USER | List products |
| GET | `/api/products/{id}` | USER | Fetch product |
| GET | `/api/status` | public | Gateway status |
| GET | `/api/metrics/limits` | public | Current shared mode and route limits |
| PUT | `/api/admin/mode` | ADMIN | Select FIXED/ADAPTIVE |
| PUT | `/api/admin/limits/{route}` | ADMIN | Set route refill limit |

`/actuator/health/**` and `/actuator/prometheus` are public for local probes/scraping. Production deployments should restrict scrape endpoints to monitoring networks.
