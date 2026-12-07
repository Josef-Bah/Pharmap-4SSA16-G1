# Candidature Service — Atelier 3

Spring Boot service for application CRUD, persistence, Eureka registration, and synchronous OpenFeign calls to the candidate and job services.

Remote HTTP errors are translated by a custom Feign `ErrorDecoder`. Resilience4j circuit breakers protect both integrations, and `JobClient` has a fallback that returns the same explicit 404, 502, or 503 business errors rather than accepting an unverified application.

## Prerequisites

- Eureka at `http://localhost:8761/eureka/`
- The `CANDIDAT` and `JOB` services from `Backend/candidat-service` and `Backend/job-service`
- XAMPP MySQL/MariaDB running locally on `localhost:3306`; the `xampp` profile uses `root` with an empty password and creates `pharmap_candidature` if needed

With reference validation enabled (the default), Candidature verifies candidate and job references through Eureka and OpenFeign. Start both dependency services before testing create or detail requests. For isolated CRUD demonstrations only, set `VALIDATE_REFERENCES=false`; this skips remote validation and is not suitable for workshop validation.

Port `8089` is used because `8085` is already assigned to `reservation-service`, while `8087` and `8088` are used for the documented Stock and Pharmacy load-balancing demonstrations. Configure the database with `DB_URL`, `DB_USER`, and `DB_PASSWORD` if the defaults do not match your local setup. Eureka can be changed with `EUREKA_URL`.

## Run

Start XAMPP MySQL and Eureka. Run each command in its own terminal:

```powershell
cd Backend\candidat-service
mvn '-Dspring-boot.run.profiles=xampp' spring-boot:run
```

```powershell
cd Backend\job-service
mvn '-Dspring-boot.run.profiles=xampp' spring-boot:run
```

```powershell
cd Backend\candidature-service
mvn '-Dspring-boot.run.profiles=xampp' spring-boot:run
```

- Swagger UI: `http://localhost:8089/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8089/v3/api-docs`
- Through the API Gateway: `http://localhost:18080/swagger-ui.html` (select `candidature-service`)

## API

Base path: `/mic3/candidature/applications`

| Method | Path | Purpose |
|---|---|---|
| GET | `/` | List applications; optional `candidateId`, `jobId`, and `status` filters can be combined |
| GET | `/{id}` | Get an application enriched with candidate and job details |
| POST | `/` | Create an application |
| PUT | `/{id}` | Update its motivation and optional application date |
| PUT | `/{id}/decision` | Accept or reject a pending application |
| DELETE | `/{id}` | Delete a pending application |

Example create request:

```json
{
  "candidateId": 1,
  "jobId": 10,
  "motivation": "Je souhaite rejoindre votre équipe."
}
```

`applicationDate` is optional and defaults to today. Future dates are rejected. A job that is not available and a duplicate `(candidateId, jobId)` pair return `409`; missing remote references return `404`. An unavailable dependency returns `503`, and an invalid remote response returns `502`.

## Workshop evidence

The local captures are in [`Documentation/Captures`](../../Documentation/Captures/):

- [Eureka registry](../../Documentation/Captures/atelier3-eureka.png)
- [Candidature Swagger through the Gateway](../../Documentation/Captures/atelier3-swagger.png)
- [CANDIDAT Swagger through the Gateway](../../Documentation/Captures/atelier3-candidat-swagger.png)
- [JOB Swagger through the Gateway](../../Documentation/Captures/atelier3-job-swagger.png)
- [Successful create (201)](../../Documentation/Captures/atelier3-post-201.png)
- [Duplicate create (409)](../../Documentation/Captures/atelier3-post-409.png)

The Eureka screenshot shows `CANDIDAT`, `JOB`, and `CANDIDATURE-SERVICE` registered as `UP`. The 201 and duplicate 409 screenshots were captured through Gateway Swagger with reference validation enabled, using the running candidate and job services. Keep reference validation enabled for normal use.
