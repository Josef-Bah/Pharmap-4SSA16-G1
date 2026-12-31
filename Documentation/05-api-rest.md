# 5. API REST : principaux endpoints

Tous les appels API passent par l'**API Gateway** (`http://localhost:8080`). Le portail Swagger agrege les contrats des six microservices sur `http://localhost:8080/swagger-ui.html`; les services exposent aussi leur propre Swagger UI sur leur port respectif. Toutes les routes `/api/**`, y compris les routes `/status`, exigent un bearer JWT Keycloak. Seuls Swagger/OpenAPI et Actuator `health`/`info` sont publics. Les roles realm `USER`, `PHARMACIST` et `ADMIN` sont convertis en `ROLE_*`; voir [10-keycloak-security.md](10-keycloak-security.md) pour les comptes et tests.

Conventions : JSON, verbes HTTP standards, codes de statut explicites (`201` + en-tête `Location` à la création, `400` validation, `404` introuvable, `409` conflit d'état, `503` service dépendant indisponible), erreurs au format `{ "timestamp", "status", "error", "message", "path" }`.

Les tableaux ci-dessous décrivent le contrat fonctionnel cible; ils ne signifient pas que tous ces endpoints métier sont déjà implementes. Les endpoints `/api/{service}/status` signales ci-dessous servent uniquement a verifier le routage Gateway et ne valident pas la base de donnees.

## `pharmacy-service` (:8081)

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| GET | `/api/pharmacies/status` | 200 | Vérifier que l'API du service répond | USER, PHARMACIST, ADMIN |
| GET | `/api/pharmacies?city=` | 200 | Lister / filtrer les pharmacies | JWT requis |
| GET | `/api/pharmacies/{id}` | 200, 404 | Détail d'une pharmacie | JWT requis |
| GET | `/api/pharmacies/nearby?lat=&lng=&radius=` | 200, 400 | Pharmacies proches d'une position | JWT requis |
| GET | `/api/pharmacies/on-duty?date=` | 200 | Pharmacies de garde à une date | JWT requis |
| POST | `/api/pharmacies` | 201, 400, 409 | Créer une pharmacie | PHARMACIST, ADMIN |
| PUT | `/api/pharmacies/{id}` | 200, 400, 404 | Modifier une pharmacie | PHARMACIST, ADMIN |
| DELETE | `/api/pharmacies/{id}` | 204, 404 | Supprimer une pharmacie | ADMIN |
| POST | `/api/pharmacies/{id}/duties` | 201, 400, 404 | Ajouter une période de garde | ADMIN, PHARMACIST |

## `drug-catalog-service` (:8082)

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| GET | `/api/drugs?search=&category=` | 200 | Rechercher des médicaments | JWT requis |
| GET | `/api/drugs/{id}` | 200, 404 | Détail d'un médicament | JWT requis |
| GET | `/api/drugs/{id}/equivalents` | 200, 404 | Génériques équivalents | JWT requis |
| GET | `/api/categories` | 200 | Lister les catégories | JWT requis |
| POST | `/api/drugs` | 201, 400, 409 | Ajouter un médicament | PHARMACIST, ADMIN |
| PUT | `/api/drugs/{id}` | 200, 400, 404 | Modifier un médicament | PHARMACIST, ADMIN |
| DELETE | `/api/drugs/{id}` | 204, 404 | Supprimer un médicament | ADMIN |
| POST | `/api/drugs/{id}/equivalents` | 201, 404, 409 | Déclarer une équivalence | PHARMACIST, ADMIN |

## `stock-service` (:8083)

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| GET | `/api/stocks/status` | 200 | Vérifier que l'API du service répond | JWT requis |
| GET | `/api/stocks?drugId=` | 200 | Pharmacies ayant un médicament en stock | JWT requis |
| GET | `/api/stocks/pharmacy/{pharmacyId}` | 200, 404 | Stock d'une pharmacie | PHARMACIST |
| PUT | `/api/stocks/{pharmacyId}/{drugId}` | 200, 400, 404 | Mettre à jour la quantité | PHARMACIST, ADMIN |
| POST | `/api/stocks/hold` | 200, 404, 409 | Bloquer une quantité (409 si insuffisante) | interne (Reservation) |
| POST | `/api/stocks/release` | 200, 404 | Libérer une quantité bloquée | interne (Reservation) |
| GET | `/api/stocks/{id}/movements` | 200, 404 | Historique des mouvements | PHARMACIST |

## `prescription-service` (:8084)

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| GET | `/api/prescriptions/status` | 200 | Vérifier que l'API du service répond | USER, PHARMACIST, ADMIN |
| POST | `/api/prescriptions` | 201, 400, 404 | Déposer une ordonnance | USER |
| GET | `/api/prescriptions/me` | 200 | Mes ordonnances | USER |
| GET | `/api/prescriptions/pharmacy/{pharmacyId}?status=` | 200 | Ordonnances reçues par une pharmacie | PHARMACIST |
| GET | `/api/prescriptions/{id}` | 200, 403, 404 | Détail d'une ordonnance | USER, PHARMACIST |
| PATCH | `/api/prescriptions/{id}/validate` | 200, 404, 409 | Valider (409 si pas en attente) | PHARMACIST |
| PATCH | `/api/prescriptions/{id}/reject` | 200, 404, 409 | Rejeter avec un motif | PHARMACIST |
| GET | `/api/prescriptions/{id}/covers?drugId=` | 200, 404 | L'ordonnance couvre-t-elle ce médicament ? | interne (Reservation) |

## `reservation-service` (:8085)

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| GET | `/api/reservations/status` | 200 | Vérifier que l'API du service répond | USER, PHARMACIST, ADMIN |
| POST | `/api/reservations` | 201, 400, 403, 409, 503 | Créer une réservation | USER |
| GET | `/api/reservations/me` | 200 | Mes réservations | USER |
| GET | `/api/reservations/pharmacy/{pharmacyId}?status=` | 200 | Réservations d'une pharmacie | PHARMACIST |
| PATCH | `/api/reservations/{id}/accept` | 200, 404, 409 | Accepter une réservation | PHARMACIST |
| PATCH | `/api/reservations/{id}/pickup` | 200, 404, 409 | Confirmer le retrait | PHARMACIST |
| PATCH | `/api/reservations/{id}/cancel` | 200, 404, 409 | Annuler | USER, PHARMACIST |

## `notification-service` (:8086)

| Méthode | URI | Statuts | Description | Accès |
|---|---|---|---|---|
| GET | `/api/notifications/status` | 200 | Vérifier que l'API du service répond | USER, PHARMACIST, ADMIN |
| POST | `/api/alerts` | 201, 400 | S'abonner à une alerte de retour en stock | USER |
| GET | `/api/alerts/me` | 200 | Mes alertes (identité depuis le JWT) | USER |
| GET | `/api/alerts/{id}/evaluation` | 200, 404 | Evaluer une de mes alertes | propriétaire USER |
| DELETE | `/api/alerts/{id}` | 204, 404 | Supprimer une de mes alertes | propriétaire USER, ADMIN |
| GET | `/api/notifications/me?unread=true` | 200 | Mes notifications (identité depuis le JWT) | USER |
| PATCH | `/api/notifications/{id}/read` | 200, 404 | Marquer une de mes notifications comme lue | propriétaire USER |
| POST | `/api/notifications` | 201 | Créer une notification manuellement | ADMIN |

## Fonctions métier implémentées pour l'atelier RabbitMQ

Les routes ci-dessous sont implémentées et accessibles via le Gateway (`:8080`) avec un bearer JWT. Les contrats métier restant à réaliser dans d'autres séances ne sont pas couverts par ces routes.

### Drug Catalog — intégration synchrone Stock / Pharmacies

| Méthode | URI | Description |
|---|---|---|
| GET | `/api/drugs/{id}/inventory` | Détail du médicament, quantités par pharmacie et total |
| GET | `/api/drugs/replenishment-candidates?threshold=5&category={id}` | Médicaments disponibles sous le seuil global, quantités additionnées entre pharmacies |
| GET | `/api/drugs/{id}/pharmacies?city=Tunis` | Pharmacies actives de la ville qui possèdent le médicament |
| GET | `/api/drugs/{id}/equivalents/availability?city=Tunis` | Génériques équivalents en stock, triés par prix puis pharmacie |

### Endpoints de données utilisés par ces workflows

| Service | Méthode | URI | Description |
|---|---|---|---|
| Pharmacy | GET | `/api/pharmacies?city=Tunis` | Pharmacies actives, filtrage par ville facultatif |
| Pharmacy | GET | `/api/pharmacies/{id}` | Détail d'une pharmacie |
| Pharmacy | POST | `/api/pharmacies` | Enregistrer une pharmacie; active par défaut si omis |
| Stock | GET | `/api/stocks/drugs/{drugId}` | Quantités par pharmacie pour un médicament |
| Stock | GET | `/api/stocks/drugs?drugIds=1,2` | Lecture en lot des quantités |
| Stock | PUT | `/api/stocks/pharmacies/{pharmacyId}/drugs/{drugId}` | Définir la quantité physique; corps `{"quantity": 12}` |

### Notification partagée — workflows synchrones

| Méthode | URI | Description |
|---|---|---|
| POST | `/api/alerts` | Vérifier médicament, stock et pharmacies actives avant de créer une alerte; renvoie `409` si le médicament est déjà disponible dans la ville |
| GET | `/api/alerts/{id}/evaluation` | Évaluer une alerte avec les données actuelles du catalogue et du stock |

L'évaluation retourne `AVAILABLE_NOW`, `WAITING_FOR_RESTOCK`, `DRUG_WITHDRAWN` ou `INACTIVE`. La ville est comparée exactement; `radiusKm` est conservé mais aucun calcul géographique n'est encore effectué.

### Événements RabbitMQ du catalogue

Les créations, baisses/hausses de prix, retraits et déclarations d'équivalence écrivent des événements dans l'outbox MySQL avec la modification métier. Le publisher les envoie avec confirmation RabbitMQ sur l'échange topic durable `pharmap.events`; le service Notification consomme les clés `drug.#`. Les baisses de prix, retraits et équivalences créent des notifications pour les abonnés concernés; les événements de création sont journalisés. La livraison est idempotente par ID d'événement, avec une file de lettres mortes pour les messages invalides après trois tentatives.

Voir [09-rabbitmq-workflows.md](./09-rabbitmq-workflows.md) pour le démarrage et le scénario de test Postman étape par étape.

