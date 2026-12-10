# Candidat Service

Spring Boot REST service that owns candidate records and registers in Eureka as `CANDIDAT`. Its response contract matches the Candidature OpenFeign client, including the nested address.

## Run

Start Eureka and XAMPP MySQL/MariaDB on port `3306`, then run:

```powershell
cd Backend\candidat-service
mvn '-Dspring-boot.run.profiles=xampp' spring-boot:run
```

The service listens on port `8090` by default and creates the `pharmap_candidat` database when needed. Override `SERVER_PORT`, `EUREKA_URL`, `DB_URL`, `DB_USER`, or `DB_PASSWORD` for another environment.

## API

Base path: `/mic1/candidates`

| Method | Path | Purpose |
|---|---|---|
| GET | `/` | List candidates |
| GET | `/{id}` | Get a candidate |
| POST | `/` | Create a candidate |
| PUT | `/{id}` | Update a candidate |
| DELETE | `/{id}` | Delete a candidate |

Example request:

```json
{
  "firstname": "Ada",
  "lastname": "Lovelace",
  "email": "ada@example.test",
  "address": {
    "street": "1 rue de Test",
    "city": "Tunis",
    "postalCode": "1000",
    "country": "TN"
  }
}
```

Swagger UI is at `http://localhost:8090/swagger-ui.html`; through the Gateway use `http://localhost:18080/swagger-ui.html` and select `CANDIDAT`.
Candidate email addresses must be unique; reusing one returns HTTP 409.

## RabbitMQ workshop

This service declares the durable `jobQueue` and consumes new-offer notifications published
by `job-service`. The consumer writes each received notification to the application log.
With RabbitMQ running locally on `5672`, messages published while this service is stopped
remain queued and are consumed after it restarts. See the [project README](../../README.md#atelier-rabbitmq-et-homework-stock)
for the test sequence and screenshots.
