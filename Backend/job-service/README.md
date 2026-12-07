# Job Service

Spring Boot REST service that owns job offers and registers in Eureka as `JOB`. Its response contract matches the Candidature OpenFeign client.

## Run

Start Eureka and XAMPP MySQL/MariaDB on port `3306`, then run:

```powershell
cd Backend\job-service
mvn '-Dspring-boot.run.profiles=xampp' spring-boot:run
```

The service listens on port `8091` by default and creates the `pharmap_job` database when needed. Override `SERVER_PORT`, `EUREKA_URL`, `DB_URL`, `DB_USER`, or `DB_PASSWORD` for another environment.

## API

Base path: `/api/jobs`

| Method | Path | Purpose |
|---|---|---|
| GET | `/` | List job offers |
| GET | `/{id}` | Get a job offer |
| POST | `/` | Create a job offer |
| PUT | `/{id}` | Update a job offer |
| DELETE | `/{id}` | Delete a job offer |

Example request:

```json
{
  "name": "Développeuse",
  "description": "Offre de test",
  "available": true,
  "date": "2026-12-07"
}
```

An unavailable offer is returned with HTTP 200 and `"available": false`; Candidature then rejects a new application with HTTP 409. Swagger UI is at `http://localhost:8091/swagger-ui.html`; through the Gateway use `http://localhost:18080/swagger-ui.html` and select `JOB`.
