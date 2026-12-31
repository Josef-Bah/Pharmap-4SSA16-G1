# notification-service

**MS6 · Alertes et notifications (microservice commun)** : responsable : **Groupe**

| | |
|---|---|
| Port | `8086` |
| Base | MongoDB `pharmap_notification` |
| Swagger direct | http://localhost:8086/swagger-ui/index.html |
| Swagger Gateway | http://localhost:8080/notification-service/swagger-ui/index.html |
| Eureka | http://localhost:8761 |
| Gateway | http://localhost:8080 |

## Responsabilités

- Consommer tous les événements métier publiés sur l’échange RabbitMQ `pharmap.events`.
- Conserver un journal des événements reçus dans MongoDB.
- Créer des notifications patient, pharmacien ou rôle global.
- Gérer les abonnements « prévenir-moi quand ce médicament revient en stock ».
- Marquer une notification comme lue.
- Fournir une API REST via l’API Gateway.
- Valider les tokens JWT Keycloak et appliquer les rôles.

## Documents MongoDB

### notifications

- `recipientKeycloakId` : destinataire patient ou utilisateur.
- `audienceRole` : rôle global lorsque aucun destinataire individuel.
- `type` : routing key métier.
- `title`, `message`.
- `referenceId`.
- `payload` : JSON original de l’événement.
- `read`, `createdAt`.

### alerts

- `patientKeycloakId`.
- `drugId`.
- `city`, `radiusKm`.
- `active`, `createdAt`.

### events_log

- `source`, `routingKey`, `payload`, `receivedAt`.

## API REST

| Méthode | URI | Description | Rôle |
|---|---|---|---|
| POST | `/api/alerts` | Créer une alerte retour stock | PATIENT |
| GET | `/api/alerts/me` | Mes alertes | PATIENT |
| DELETE | `/api/alerts/{id}` | Désactiver une alerte | PATIENT |
| GET | `/api/notifications/me?unread=true` | Mes notifications | PATIENT, PHARMACIST |
| GET | `/api/notifications/role/{role}` | Notifications d’un rôle | PATIENT, PHARMACIST |
| GET | `/api/notifications/{id}` | Détail | PATIENT, PHARMACIST |
| POST | `/api/notifications` | Création manuelle | ADMIN |
| PATCH | `/api/notifications/{id}/read` | Marquer comme lue | PATIENT, PHARMACIST |
| DELETE | `/api/notifications/{id}` | Supprimer | ADMIN |

Toutes les URLs sont appelées via Gateway :

```text
http://localhost:8080/api/alerts
http://localhost:8080/api/notifications
```

## Événements consommés

La queue `notification.events` est liée à `pharmap.events` avec `#`.

- `reservation.created`, `reservation.accepted`, `reservation.cancelled`, `reservation.expired`
- `prescription.validated`, `prescription.rejected`
- `pharmacy.duty.changed`
- `stock.replenished`, `stock.out`

Pour `reservation.*`, le champ `patientKeycloakId` devient le destinataire. Pour `pharmacy.duty.changed`, une notification globale est créée pour `PHARMACIST`. Pour `stock.replenished`, les alertes actives correspondant au `drugId` reçoivent une notification individuelle.

## Sécurité

Keycloak realm `pharmap`, client `pharmap-api`.

Rôles :

- `PATIENT`
- `PHARMACIST`
- `ADMIN`

Sans token : 401. Mauvais rôle : 403. Le JWT est validé avec issuer et JWK Set URI.

## Docker

```powershell
docker compose up -d --build eureka-server mongodb rabbitmq keycloak notification-service api-gateway
```

Le service utilise MongoDB dans le réseau Docker, RabbitMQ et Eureka. `NOTIFICATION_SECURITY_ENABLED=true` active JWT.

## Tests

```powershell
cd Backend\notification-service
.\mvnw.cmd test
```

Les tests unitaires utilisent Mockito et ne nécessitent pas MongoDB, RabbitMQ ou Keycloak.
