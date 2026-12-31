# notification-service

**MS6 · Alertes et notifications (microservice commun, technologie avancée)** : responsable : **Groupe (commun)**

| | |
|---|---|
| Port | `8086` |
| Base de données | MongoDB (`pharmap_notification`) : conteneur `mongodb`, port 27017 |
| Swagger UI | http://localhost:8086/swagger-ui.html |

## Responsabilités
- Gérer les abonnements « prévenez-moi quand ce médicament revient en stock ».
- Consommer les événements de tous les services et produire des notifications.
- Conserver l'historique des notifications et des événements reçus.

## Entités
- **alerts (document)** : { patientId, drugId, drugName, city, createdAt }
- **notifications (document)** : { recipient, type, title, message, payload: {...}, read, createdAt }
- **events_log (document)** : { eventType, author, payload: {...}, notifications, receivedAt }

**Choix de la base :** MongoDB (technologie avancée imposée) : le contenu (payload) varie selon le type d'événement, fort volume d'écritures, schéma flexible orienté documents.

## API REST

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| POST | `/api/alerts` | 201, 400, 409 | S'abonner à une alerte de retour en stock | PATIENT |
| GET | `/api/alerts/me` | 200 | Mes alertes | PATIENT |
| DELETE | `/api/alerts/{id}` | 204, 404 | Supprimer une alerte | PATIENT |
| GET | `/api/notifications/me?unread=true` | 200 | Mes notifications | PATIENT, PHARMACIST |
| PATCH | `/api/notifications/{id}/read` | 200, 404 | Marquer comme lue | PATIENT, PHARMACIST |
| DELETE | `/api/notifications/{id}` | 204, 404 | Supprimer une notification | PATIENT, PHARMACIST |
| GET | `/api/notifications/events` | 200 | Journal des événements reçus | ADMIN |

## Interactions
- **Appelle (OpenFeign)** : `drug-catalog-service`, `pharmacy-service`, par leur nom Eureka
- **Appelé par** : uniquement via l'API Gateway
- **Publie** : aucun événement
- **Consomme** : `stock.replenished / stock.out`, `reservation.*`, `prescription.*`, `pharmacy.duty.changed`, `drug.#`
- **En cas de panne** : Si le catalogue ou `pharmacy-service` est indisponible, il continue avec une réponse de remplacement. S'il est lui-même en panne, les messages restent dans la file RabbitMQ et sont traités à son redémarrage. Un message impossible à traiter part, après plusieurs essais, dans `notification.events.dlq`.

## Comment ça marche

| Étape | Classe |
|---|---|
| Un message arrive dans la file `notification.events` ; son jeton est validé pour connaître l'auteur | `event/EventListener` |
| L'événement est transformé en notifications ; un message reçu deux fois n'en crée pas deux | `service/EventService` |
| L'utilisateur lit seulement ses notifications (`sub` du jeton) et celles de sa pharmacie (`pharmacyId`) | `security/Caller`, `service/NotificationService` |
| Alertes de retour en stock | `service/AlertService` |

## Lancer le service

```bash
# 1. Démarrer la base et le broker (depuis la racine du dépôt)
docker compose up -d mongodb rabbitmq
# 2. Démarrer le service (ou depuis l'IDE)
cd Backend/notification-service
./mvnw spring-boot:run
```

Dans Docker, avec toute l'application : `docker compose up -d` depuis la racine. Tests : `./mvnw test`, sans aucune infrastructure.

Le service démarre même sans Eureka ni Config Server (ils sont optionnels en local).
