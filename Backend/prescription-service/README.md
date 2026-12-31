# prescription-service

**MS4 · Ordonnances** : responsable : **Mohamed Dhia Rached**

| | |
|---|---|
| Port | `8084` |
| Base de données | MySQL (`pharmap_prescription`) : port hôte 3310, conteneur `mysql-prescription` |
| Swagger UI | http://localhost:8084/swagger-ui.html (aussi via la Gateway : `/v3/api-docs/prescription-service`) |
| Actuator | http://localhost:8084/actuator/health · `/actuator/info` · `/actuator/metrics` |
| Eureka | s'enregistre sous `PRESCRIPTION-SERVICE` |

## Responsabilités
- Permettre au patient de déposer une ordonnance (médicaments, quantités, posologie).
- Permettre au pharmacien de valider ou rejeter l'ordonnance reçue.
- Indiquer si une ordonnance validée couvre un médicament donné (appelé par `reservation-service`).
- Suivre l'utilisation de l'ordonnance au fil des réservations, et son expiration.

## Modèle

- **Prescription** : id, patientKeycloakId, pharmacyId, doctorName, issueDate, expiryDate, status, rejectionReason, createdAt, decidedAt
- **PrescriptionLine** (composition, cascade + orphanRemoval) : id, drugId, drugName (relevé dans le catalogue au dépôt), quantity, posology, reservedQuantity
- **ReservationAllocation** : imputation d'une réservation sur une ligne (unicité sur `reservationId` → traitement idempotent des événements)

Cycle de vie :

```
PENDING --validate--> VALIDATED --(toutes les lignes réservées)--> USED
   |                     |  ^                                        |
   |                     |  +------(réservation annulée/expirée)------+
   +--reject--> REJECTED +--(date dépassée, tâche planifiée)--> EXPIRED
```

Règles : une ordonnance est valable **3 mois au plus** ; elle ne peut pas être déposée expirée ni avec une date d'émission future ; un médicament ne peut apparaître qu'une fois ; seule une ordonnance `PENDING` peut être validée ou rejetée (sinon **409**) ; le rejet exige un motif ; un patient ne voit que ses ordonnances (**403**).

## API REST

| Méthode | URI | Statuts | Description |
|---|---|---|---|
| POST | `/api/prescriptions` | 201, 400, 404, 409, 503 | Déposer une ordonnance (le patient est celui du jeton) |
| GET | `/api/prescriptions/me` | 200 | Mes ordonnances |
| GET | `/api/prescriptions/pharmacy/{pharmacyId}?status=` | 200 | Ordonnances reçues par une pharmacie |
| GET | `/api/prescriptions/{id}` | 200, 403, 404 | Détail |
| PATCH | `/api/prescriptions/{id}/validate` | 200, 404, 409 | Valider |
| PATCH | `/api/prescriptions/{id}/reject` | 200, 400, 404, 409 | Rejeter avec un motif |
| DELETE | `/api/prescriptions/{id}` | 204, 403, 404, 409 | Retirer (si aucune réservation ne l'utilise) |
| GET | `/api/prescriptions/{id}/covers?drugId=` | 200, 404 | Couverture (booléen, interne : reservation-service) |
| GET | `/api/prescriptions/{id}/coverage?drugId=` | 200, 404 | Couverture détaillée (quantité restante, motif) |
| GET | `/api/prescriptions/{id}/quote` | 200, 404, 503 | Devis de l'ordonnance |
| GET | `/api/prescriptions/{id}/generics` | 200, 404, 503 | Génériques moins chers |
| GET | `/api/prescriptions/{id}/availability` | 200, 404, 503 | Où se procurer l'ordonnance |

Tous ces appels demandent un **jeton Keycloak** (`Authorization: Bearer ...`) : **401** sans jeton, **403** si le rôle ou l'ordonnance ne convient pas. Droits détaillés : [Sécurité](../../Documentation/09-securite-prescription.md).

Erreurs au format unique `{ timestamp, status, error, message, path, details }`.

## Homework : communication synchrone et asynchrone

### Synchrone (OpenFeign + Resilience4j)

Chaque appel passe par un **circuit breaker** (`RemoteCalls`) : 50 % d'échecs sur 10 appels → circuit ouvert 10 s, délai max 3 s. Un 404 du service appelé n'est pas une panne (référence introuvable) ; une panne donne une réponse propre **503**.

| # | Fonctionnalité | Services appelés | Logique métier |
|---|---|---|---|
| S1 | **Devis** `GET /{id}/quote` | `drug-catalog-service` | Prix actuel × quantité par ligne, total de l'ordonnance, alertes : médicament retiré du marché, en vente libre (ordonnance inutile), prix inconnu. |
| S2 | **Génériques moins chers** `GET /{id}/generics` | `drug-catalog-service` (`/drugs/{id}` + `/drugs/{id}/equivalents`) | Pour chaque ligne, équivalents encore commercialisés **moins chers** (ou de remplacement si le médicament est retiré), triés par économie ; économie maximale sur l'ordonnance. |
| S3 | **Dépôt vérifié** `POST /api/prescriptions` | `pharmacy-service` + `drug-catalog-service` | La pharmacie destinataire doit exister (404 sinon) ; chaque médicament doit exister (404) et ne pas être retiré du marché (409) ; son nom est conservé sur la ligne. Service indisponible → 503, rien n'est enregistré. |
| S4 | **Disponibilité** `GET /{id}/availability` | `stock-service` + `pharmacy-service` + `drug-catalog-service` | Stock de la pharmacie destinataire pour chaque quantité **restant à servir** ; pour chaque ligne manquante, pharmacies qui ont assez d'unités (stock) avec nom, ville, téléphone (pharmacy) ; conseil (« tous les manquants sont chez … »). |

S1, S2 : un seul microservice · S3, S4 : au moins deux microservices.

### Asynchrone (RabbitMQ, exchange topic `pharmap.events`)

Les événements sont publiés **après le commit** (`@TransactionalEventListener(AFTER_COMMIT)`) : aucun message n'annonce un changement annulé par un rollback. Messages JSON persistants.

| # | Fonctionnalité | Sens | Routing key | Logique métier |
|---|---|---|---|---|
| A1 | Validation par le pharmacien | publie | `prescription.validated` | Le patient est prévenu (notification-service) qu'il peut réserver ses médicaments. |
| A2 | Rejet motivé | publie | `prescription.rejected` | Le motif est transmis pour que le patient redépose une ordonnance correcte. |
| A3 | **Suivi de l'utilisation** | consomme `reservation.accepted` / `reservation.cancelled` / `reservation.expired` (file `prescription.reservation-events`) ; publie `prescription.used` | Une réservation acceptée est imputée sur l'ordonnance validée du patient (même pharmacie, même médicament, la plus proche de l'expiration). Quand tout est réservé → `USED` + `prescription.used` ; une annulation ou expiration rend les unités et rouvre l'ordonnance. Idempotent (un message rejoué n'est compté qu'une fois). |
| A4 | Expiration | publie | `prescription.expired` | Tâche planifiée (toutes les heures) : les ordonnances échues passent à `EXPIRED`. |

Également publié au dépôt : `prescription.submitted` (le pharmacien est prévenu d'une nouvelle ordonnance).

### Observabilité
- `/actuator/health` : base, RabbitMQ, Eureka et l'indicateur métier **`prescriptionBacklog`** (ordonnances par statut, ordonnances en attente depuis plus de 24 h).
- `/actuator/info` : nom, description, version, responsable.

## Démonstration (captures dans [`Documentation/Screenshots`](Documentation/Screenshots))

Démo réalisée avec les services réels de l'équipe enregistrés dans Eureka (pharmacy, drug-catalog, stock, reservation, prescription), RabbitMQ 3.12 et MySQL/MariaDB.

| Capture | Ce qu'elle montre |
|---|---|
| `AWD_01` | Eureka : tous les services `UP` |
| `AWD_02`, `AWD_03` | Swagger UI du service ; `/actuator/health` |
| `AWD_10` → `AWD_12` | S3 : dépôt 201 ; médicament retiré 409 ; pharmacie inconnue 404 |
| `AWD_13`, `AWD_14` | S1 devis ; S2 génériques (économie 9,400 DT avec Augmaxcil) |
| `AWD_15`, `AWD_16` | S4 disponibilité (alternative : Pharmacie du Lac) ; stock-service arrêté → 503 (circuit breaker) |
| `AWD_20` → `AWD_25` | A1/A2 : validation, rejet, logs de publication, bindings de `pharmap.events`, messages reçus dans une file d'observation |
| `AWD_26` → `AWD_29` | A3 : 3 `reservation.accepted` (dont un rejoué, ignoré) → ordonnance `USED` ; `reservation.cancelled` → `VALIDATED` ; logs ; files RabbitMQ |

Pour A3, les événements `reservation.*` ont été publiés depuis l'interface RabbitMQ avec exactement le format de `ReservationEventPublisher`. Avec la branche actuelle de reservation-service, la création échoue côté stock : l'appel `POST /api/stocks/hold` est envoyé avec `reservationId = null`, alors que stock-service l'exige.

## Homework S8 et S9 : conteneurisation et sécurité

- [Conteneurisation](../../Documentation/08-dockerisation-prescription.md) : `docker compose up -d --build frontend` lance les 16 conteneurs.
- [Sécurité Keycloak](../../Documentation/09-securite-prescription.md) : rôles, propagation du jeton (OpenFeign et RabbitMQ), claim `iss`.
- Vérification de bout en bout : `scripts\3-TESTER.bat` (26 vérifications).

| Capture | Ce qu'elle montre |
|---|---|
| `AWD_30`, `AWD_31` | realm `pharmap` et ses rôles ; page de connexion Keycloak |
| `AWD_32`, `AWD_33` | front : patient connecté ; pharmacien limité à sa pharmacie |
| `AWD_34` | message `prescription.validated` avec l'en-tête `Authorization` |
| `AWD_35` | Eureka : tous les conteneurs enregistrés, 2 instances de prescription-service |

## Lancer le service

```bash
# 1. Démarrer la base et le broker (depuis la racine du dépôt)
docker compose up -d mysql-prescription rabbitmq keycloak
# 2. Démarrer le service (ou depuis l'IDE)
cd Backend/prescription-service
./mvnw spring-boot:run
```

Variables utiles : `MESSAGING_ENABLED=false` (événements seulement journalisés, sans RabbitMQ), `VALIDATE_REFERENCES=false` (dépôt sans appel aux autres services), `EUREKA_URL`, `DB_URL`, `DB_DIALECT`.

Tests : `./mvnw test` (43 tests, aucune infrastructure : H2, clients Feign, broker et jetons simulés).
