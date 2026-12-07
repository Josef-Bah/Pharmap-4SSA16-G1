# API Gateway - Homework S6

## Architecture and routes

The browser and Postman use the Gateway as their only API entry point. Its default port is `8080`; on this workstation that port belongs to Oracle XML DB, so run the Gateway on `18080` and use `http://localhost:18080`. The Gateway registers as `api-gateway` in Eureka and resolves each `lb://` destination through the Eureka registry; service ports are not part of client URLs.

```mermaid
flowchart LR
    Client[Browser / Postman] --> Gateway[API Gateway :18080]
    Gateway <--> Eureka[Eureka :8761 / :8762]
    Gateway --> Pharmacy[pharmacy-service]
    Gateway --> Drugs[drug-catalog-service]
    Gateway --> Stock[stock-service]
    Gateway --> Prescriptions[prescription-service]
    Gateway --> Reservations[reservation-service]
    Gateway --> Notifications[notification-service]
    Gateway --> Candidature[candidature-service]
    Gateway --> Candidat[CANDIDAT]
    Gateway --> Job[JOB]
```

| Service ID | Gateway business path | OpenAPI through Gateway |
|---|---|---|
| `pharmacy-service` | `/api/pharmacies/**` | `/v3/api-docs/pharmacy-service` |
| `drug-catalog-service` | `/api/drugs/**`, `/api/categories/**` | `/v3/api-docs/drug-catalog-service` |
| `stock-service` | `/api/stocks/**` | `/v3/api-docs/stock-service` |
| `prescription-service` | `/api/prescriptions/**` | `/v3/api-docs/prescription-service` |
| `reservation-service` | `/api/reservations/**` | `/v3/api-docs/reservation-service` |
| `notification-service` | `/api/alerts/**`, `/api/notifications/**` | `/v3/api-docs/notification-service` |
| `candidature-service` | `/mic3/candidature/**` | `/v3/api-docs/candidature-service` |
| `CANDIDAT` | `/mic1/candidates/**` | `/v3/api-docs/CANDIDAT` |
| `JOB` | `/api/jobs/**` | `/v3/api-docs/JOB` |

The paths match the APIs implemented by the corresponding services. Candidate, Job, and Candidature have persistent CRUD APIs; several of the older service routes remain GET smoke-test demos.

## Eureka and startup

The Gateway registers and fetches the registry from `http://localhost:8761/eureka/` and `http://localhost:8762/eureka/` by default. Override both with `EUREKA_URL` when using a different registry setup.
For local runs, each service advertises `localhost` so the Gateway reaches its registered address on the same machine. If services run on another host, set `EUREKA_INSTANCE_HOST` to a hostname or IP reachable from the Gateway before starting them.

Start Eureka (and its peer, if configured), then start the Gateway:

```powershell
cd Backend\eureka-server
mvn spring-boot:run

cd ..\api-gateway
$env:SERVER_PORT = "18080"
mvn spring-boot:run
```

The Gateway should appear as `API-GATEWAY` in the Eureka dashboard at `http://localhost:8761` (and `http://localhost:8762` when the peer is running). Gateway health is available at `http://localhost:18080/actuator/health`. On machines where port `8080` is free, the environment override can be omitted.

## Demo smoke endpoints

The five GET demo endpoints return empty arrays and do not require external databases. For the JPA-backed demo services, run each in a separate PowerShell terminal with the test H2 classpath. Example for Pharmacy:

```powershell
cd Backend\pharmacy-service
$env:SERVER_PORT = "8081"
$env:EUREKA_URL = "http://localhost:8761/eureka/"
$env:EUREKA_CLIENT_ENABLED = "true"
$env:EUREKA_CLIENT_HEALTHCHECK_ENABLED = "false"
$env:SPRING_DATASOURCE_URL = "jdbc:h2:mem:pharmacy-demo;MODE=MySQL;DB_CLOSE_DELAY=-1"
$env:SPRING_DATASOURCE_USERNAME = "sa"
$env:SPRING_DATASOURCE_PASSWORD = ""
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = "create-drop"
mvn '-Dspring-boot.run.useTestClasspath=true' '-Dspring-boot.run.profiles=test' spring-boot:run
```

Use the port and a distinct H2 database name for each service. Notification's demo GET does not access MongoDB. These settings are for the routing demonstration only; use the configured databases and implemented domain services for real business APIs.

## Load balancing

Spring Cloud LoadBalancer's default Round Robin strategy remains in use for services without a dedicated client configuration.

- `stock-service`: Random is scoped to this Eureka service ID only. At least two stock instances must be running under the same ID on different ports (the project documents ports 8083 and 8087). Repeatedly call `GET http://localhost:18080/api/stocks?drugId=1`; enable DEBUG for `org.springframework.cloud.loadbalancer.core.RandomLoadBalancer` to inspect its selections.
- `pharmacy-service`: the Gateway uses a custom Least-Active strategy. It selects a registered instance with the fewest in-flight requests and releases the count when the proxied request completes, including error or cancellation. Equal-load ties rotate across candidates. Start two or more pharmacy instances with the same Eureka name on distinct ports and issue concurrent requests to `/api/pharmacies`; the Gateway logs selections at INFO.

Run a second Stock instance for Random or a second Pharmacy instance for Least-Active. Use a distinct port and H2 database name for each:

```powershell
cd Backend\stock-service
$env:SERVER_PORT = "8087"
$env:EUREKA_URL = "http://localhost:8761/eureka/"
$env:EUREKA_CLIENT_ENABLED = "true"
$env:EUREKA_CLIENT_HEALTHCHECK_ENABLED = "false"
$env:SPRING_DATASOURCE_URL = "jdbc:h2:mem:stock-demo-2;MODE=MySQL;DB_CLOSE_DELAY=-1"
$env:SPRING_DATASOURCE_USERNAME = "sa"
$env:SPRING_DATASOURCE_PASSWORD = ""
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = "create-drop"
mvn '-Dspring-boot.run.useTestClasspath=true' '-Dspring-boot.run.profiles=test' spring-boot:run
```

For Pharmacy, use `Backend\pharmacy-service`, port `8088`, and a separate H2 database name. Confirm both registrations in Eureka before testing. Avoid sending concurrent stock mutations during this demonstration because the Stock instances use separate in-memory databases.

## Unified Swagger

Open the centralized portal at `http://localhost:18080/swagger-ui.html`; visiting `http://localhost:18080/` redirects there. Its dropdown uses Gateway-relative OpenAPI URLs for all nine services; no microservice port is exposed. Individual OpenAPI JSON is available at the paths in the route table above. Each service must be running and registered for its document to load. All services use the relative `/` server URL so Swagger UI's “Try it out” requests stay on the Gateway host.

## Postman

Import `../../postman/Pharmap - API Gateway - Homework S6.postman_collection.json` into Postman. The collection variable `gatewayBaseUrl` defaults to `http://localhost:18080` for this workstation; all requests use that variable. Change it to `http://localhost:8080` where the Gateway uses its default port. Run all six GET requests after starting the services. The five demo endpoints return `[]`; they verify routing only and are not substitutes for the documented business APIs or their authentication.

## Circuit breaker

The `stock-service` route uses the reactive Resilience4j CircuitBreaker and forwards failures to `forward:/fallback/stock`. It opens after at least three calls when at least 50% fail in a five-call window, remains open for 10 seconds, then permits two half-open probes. The fallback intentionally responds with HTTP 503 rather than looking like a successful stock operation:

```json
{
  "service": "stock-service",
  "message": "Stock Service temporairement indisponible",
  "degraded": true
}
```

Manual check:

1. Start Eureka, the Gateway, and one Stock Service instance.
2. Call `GET http://localhost:18080/api/stocks?drugId=1` and confirm the normal response.
3. Stop all Stock Service instances and send at least three requests to that Gateway URL.
4. Confirm the Gateway returns HTTP 503 with the fallback JSON while the circuit is open.
5. Restart Stock Service and wait for the 10-second open interval; successful half-open probes close the circuit.

## Observability and troubleshooting

- Gateway routing details: `org.springframework.cloud.gateway` at INFO.
- Random instance selections: `org.springframework.cloud.loadbalancer.core.RandomLoadBalancer` at DEBUG.
- Least-Active instance selections: Gateway log entries at INFO.
- Circuit state changes: `io.github.resilience4j.circuitbreaker` at INFO.
- `503` from a business route: verify that the service is registered and healthy in Eureka; Stock's configured fallback returns `503` when its circuit is open.
- `404`: check the path against the route table; a routed request can still return 404 if the destination has no matching controller.
- Missing Swagger entry/document: ensure the service is running, registered, and has SpringDoc enabled at `/v3/api-docs`.
- Fallback not reached: check the `stockService` circuit configuration, verify the Gateway route is `/api/stocks/**`, and stop all Stock instances (one healthy instance is enough to prevent connection failures).
- Multiple instances not visible: use distinct ports, keep the same `spring.application.name`, and confirm Eureka registration before making requests.
