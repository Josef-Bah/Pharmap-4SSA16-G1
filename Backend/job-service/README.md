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

## RabbitMQ workshop

Start RabbitMQ locally on its default AMQP port (`5672`). Creating an offer publishes the
persistent message `Nouvelle offre disponible : <nom>` to the durable `jobQueue`. The
`candidat-service` declares the same queue and consumes/logs the message; if it is stopped,
RabbitMQ keeps the message until the consumer returns.

RabbitMQ Management is available at `http://localhost:15672`. Screenshots for the
publish-while-consumer-is-stopped and consume-after-restart tests are linked from the
[project README](../../README.md#atelier-rabbitmq-et-homework-stock).

### Persistence test

1. Start `candidat-service` once so RabbitMQ declares `jobQueue`, then stop that service.
2. Create an offer through `POST http://localhost:8091/api/jobs`, for example:

   ```json
   {
     "name": "Offre Démo RabbitMQ",
     "description": "Vérification de la file durable",
     "available": true,
     "date": "2026-12-10"
   }
   ```

3. In Management, `jobQueue` must show `Ready = 1`; the queue is durable and the message is
   persistent.
4. Restart `candidat-service`: its log reports the received offer, and Management shows
   `Ready = 0`, `Unacked = 0`, and one active consumer.
