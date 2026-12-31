# pharmacy-service

**MS1 · Pharmacies, localisation et gardes** : responsable : **Manel Ouni**

| | |
|---|---|
| Port | `8081` |
| Base de données | MySQL (`pharmap_pharmacy`) : port hôte 3307, conteneur `mysql-pharmacy` |
| Swagger UI | http://localhost:8081/swagger-ui.html |
| Eureka | http://localhost:8763 et http://localhost:8764 |
| Diagramme de classes | [`Documentation/Diagrams/ms1-pharmacy-classes.md`](../../Documentation/Diagrams/ms1-pharmacy-classes.md) |
| Interactions (sync / async) | [`Documentation/Diagrams/ms1-pharmacy-interactions.md`](../../Documentation/Diagrams/ms1-pharmacy-interactions.md) |

## Responsabilités
- Gérer les pharmacies (identité, adresse, coordonnées GPS, téléphone, licence).
- Gérer les horaires d'ouverture et le planning des pharmacies de garde.
- Retrouver les pharmacies proches d'une position ou de garde à une date donnée.

## Entités

| Entité | Champs | Remarques |
|---|---|---|
| **Pharmacy** | id, name, address, city, latitude, longitude, phone, licenseNumber, pharmacistKeycloakId | `licenseNumber` unique (insensible à la casse) ; racine de l'agrégat |
| **OpeningHours** | id, pharmacyId, dayOfWeek, openTime, closeTime | plusieurs plages par jour possibles (pause déjeuner), sans chevauchement |
| **DutySchedule** | id, pharmacyId, startDate, endDate | période de garde, bornes **incluses** |

Horaires et gardes sont supprimés avec leur pharmacie (cascade). Les autres services référencent une pharmacie par son seul `id`.

**Choix de la base :** Données relationnelles (pharmacie → horaires → gardes) avec intégrité référentielle ; requêtes par ville, date et zone géographique.

## API REST

Via la Gateway : `http://localhost:8080/api/pharmacies/...` (ou directement `:8081`). JSON partout.

| Méthode | URI | Statuts | Description | Accès (S8) |
|---|---|---|---|---|
| GET | `/api/pharmacies?city=` | 200 | Lister / filtrer par ville (insensible à la casse), triées par nom | public |
| GET | `/api/pharmacies/{id}` | 200, 404 | Détail, avec horaires et gardes à venir | public |
| GET | `/api/pharmacies/nearby?lat=&lng=&radius=` | 200, 400 | Pharmacies dans un rayon (km, défaut 5, max 100), de la plus proche à la plus éloignée, avec `distanceKm` | public |
| GET | `/api/pharmacies/on-duty?date=` | 200, 400 | Pharmacies de garde à une date (`yyyy-MM-dd`, défaut : aujourd'hui en Tunisie) | public |
| POST | `/api/pharmacies` | 201, 400, 409 | Créer une pharmacie (`Location` renvoyé ; 409 si licence déjà utilisée) | ADMIN |
| PUT | `/api/pharmacies/{id}` | 200, 400, 404, 409 | Modifier une pharmacie (`pharmacistKeycloakId` omis = inchangé) | ADMIN, PHARMACIST |
| DELETE | `/api/pharmacies/{id}` | 204, 404 | Supprimer (avec horaires et gardes) | ADMIN |
| POST | `/api/pharmacies/{id}/duties` | 201, 400, 404 | Ajouter une période de garde ; **publie `pharmacy.duty.changed`** | ADMIN, PHARMACIST |
| GET | `/api/pharmacies/{id}/duties` | 200, 404 | Lister les gardes d'une pharmacie | public |
| DELETE | `/api/pharmacies/{id}/duties/{dutyId}` | 204, 404 | Retirer une garde ; **publie `pharmacy.duty.changed`** | ADMIN, PHARMACIST |
| GET | `/api/pharmacies/{id}/opening-hours` | 200, 404 | Horaires hebdomadaires | public |
| PUT | `/api/pharmacies/{id}/opening-hours` | 200, 400, 404 | Remplacer tous les horaires (liste vide = effacer) | ADMIN, PHARMACIST |

Les 8 premiers endpoints sont le contrat figé en S4 ; les 4 derniers (gardes : consultation/suppression, horaires) complètent le modèle (user story Ph4 : « déclarer mes horaires et mes gardes »).

### Exemples

```bash
# Pharmacies à moins de 6 km du centre de Tunis
curl "http://localhost:8081/api/pharmacies/nearby?lat=36.8065&lng=10.1815&radius=6"
# -> [{"id":1,"name":"Pharmacie Lafayette", ... ,"distanceKm":0.82}, ...]

# Pharmacies de garde le 24 décembre 2026
curl "http://localhost:8081/api/pharmacies/on-duty?date=2026-12-24"

# Créer une pharmacie
curl -i -X POST http://localhost:8081/api/pharmacies -H "Content-Type: application/json" -d '{
  "name":"Pharmacie Centrale","address":"1 Rue de Marseille","city":"Tunis",
  "latitude":36.80,"longitude":10.18,"phone":"71 123 456","licenseNumber":"TN-PH-1234"}'
# -> 201 Created, Location: http://localhost:8081/api/pharmacies/9

# Déclarer les horaires (deux plages le mercredi)
curl -X PUT http://localhost:8081/api/pharmacies/9/opening-hours -H "Content-Type: application/json" -d '{
  "openingHours":[
    {"dayOfWeek":"WEDNESDAY","openTime":"08:00","closeTime":"12:30"},
    {"dayOfWeek":"WEDNESDAY","openTime":"14:00","closeTime":"19:00"}]}'

# Ajouter une garde (publie l'événement)
curl -X POST http://localhost:8081/api/pharmacies/9/duties -H "Content-Type: application/json" \
  -d '{"startDate":"2026-12-21","endDate":"2026-12-27"}'
```

### Format d'erreur (commun à tous les services)

```json
{ "timestamp": "2026-11-11T23:08:59.166Z", "status": 404, "error": "Not Found",
  "message": "Pharmacy 999 not found", "path": "/api/pharmacies/999" }
```

| Statut | Quand |
|---|---|
| 400 | Corps invalide (champs listés dans `message`), JSON mal formé, paramètre manquant / mal typé / hors bornes, `endDate` < `startDate`, plage horaire incohérente ou qui chevauche une autre |
| 401 | Écriture sans jeton, ou jeton invalide ou expiré |
| 403 | Rôle insuffisant, ou pharmacie d'un autre pharmacien |
| 404 | Pharmacie (ou garde) inconnue |
| 409 | Numéro de licence déjà utilisé |
| 500 | Erreur inattendue (message générique, détail dans les logs uniquement) |

Les écritures demandent un jeton Keycloak (`-H "Authorization: Bearer $TOKEN"`) : voir [Sécurité Keycloak](../../Documentation/09-securite-keycloak.md). Un `PHARMACIST` ne modifie que la pharmacie de son claim `pharmacyId`, et `pharmacistKeycloakId` n'est visible et modifiable que par un `ADMIN`.

## Interactions

| Sens | Service | Mode | Détail |
|---|---|---|---|
| Appelé par | `stock-service` | Synchrone (OpenFeign) | `GET /api/pharmacies/{id}` : la pharmacie existe-t-elle ? |
| Appelé par | `prescription-service` | Synchrone (OpenFeign) | idem, pharmacie destinataire de l'ordonnance |
| Appelé par | `reservation-service` | Synchrone (OpenFeign) | idem, pharmacie de la réservation |
| Publie | `notification-service` (consommateur) | Asynchrone (RabbitMQ) | `pharmacy.duty.changed` |
| Appelle | aucun service | n/a | MS1 est un service « source » |
| Consomme | aucun événement | n/a | |

**En cas de panne.** MS1 n'appelle personne : rien ne peut le bloquer. S'il est indisponible, ce sont les appelants qui se protègent (circuit breaker Resilience4j + fallback 503). Si RabbitMQ est indisponible, la requête du pharmacien réussit quand même : l'événement est publié **après le commit** et un échec est seulement journalisé (livraison « au mieux », sans reprise ; acceptable pour une information de garde).

### Événement publié : `pharmacy.duty.changed`

Exchange **`pharmap.events`** (topic, durable), routing key **`pharmacy.duty.changed`**, corps JSON :

```json
{ "action": "ADDED", "pharmacyId": 9, "pharmacyName": "Pharmacie Centrale", "city": "Tunis",
  "startDate": "2026-12-21", "endDate": "2026-12-27", "occurredAt": "2026-11-11T23:08:59.166Z" }
```

`action` vaut `ADDED` ou `REMOVED`. Le consommateur doit déclarer **son propre DTO** (le type n'est pas partagé entre services) et sa propre file liée à `pharmacy.duty.changed` (ou `pharmacy.#`). L'en-tête `Authorization` du message porte le jeton de l'utilisateur à l'origine du changement.

## Lancer le service

```bash
# 1. Démarrer la base et le broker (depuis la racine du dépôt)
docker compose up -d mysql-pharmacy rabbitmq keycloak
# 2. Démarrer le service (ou depuis l'IDE)
cd Backend/pharmacy-service
./mvnw spring-boot:run
```

Le service démarre même sans Eureka, Config Server ni RabbitMQ (optionnels en local). Au premier démarrage sur une base **vide**, 8 pharmacies de démonstration (ids 1 à 8, horaires et gardes tournantes) sont créées ; `SEED_DEMO_DATA=false` désactive ce jeu de données.

### Avec Docker

Depuis la racine du dépôt, `docker compose up -d --build frontend` lance deux instances du service et tout ce dont elles dépendent. Chaque réponse porte l'en-tête `X-Served-By`, qui nomme l'instance (variable `INSTANCE_ID`). Détails : [`Documentation/08-dockerisation.md`](../../Documentation/08-dockerisation.md).

## Eureka et instances multiples

`pharmacy-service` s'enregistre auprès des deux registres Eureka locaux (`8763` et `8764`). Les URL restent configurables avec `EUREKA_URL` (séparées par des virgules). Les deux instances Eureka se répliquent entre elles ; démarrer les deux permet donc de retrouver l'ensemble des microservices sur chacun des dashboards. La santé du service est exposée séparément par Actuator, sans laisser l'absence du Config Server optionnel modifier son statut d'enregistrement.

Depuis deux terminaux PowerShell distincts, à partir de `Backend\eureka-server` :

```powershell
$env:SERVER_PORT = "8763"
$env:EUREKA_PEERS = "http://localhost:8764/eureka/"
.\mvnw.cmd spring-boot:run
```

```powershell
$env:SERVER_PORT = "8764"
$env:EUREKA_PEERS = "http://localhost:8763/eureka/"
.\mvnw.cmd spring-boot:run
```

Démarrer ensuite MySQL et RabbitMQ (`docker compose up -d mysql-pharmacy rabbitmq` depuis la racine), puis l'instance principale depuis `Backend\pharmacy-service` :

```powershell
$env:SERVER_PORT = "8081"
.\mvnw.cmd spring-boot:run
```

Après sa première initialisation, démarrer une seconde instance du même service (même base) dans un autre terminal :

```powershell
$env:SERVER_PORT = "8087"
.\mvnw.cmd spring-boot:run
```

Vérifier `http://localhost:8763` et `http://localhost:8764` : `PHARMACY-SERVICE` doit afficher deux instances. `SERVER_PORT` fournit un port d'instance unique ; les autres membres peuvent appliquer la même méthode à leur service.

## Observabilité (Spring Boot Actuator)

Les endpoints exposés sont volontairement limités aux informations de santé, d'identification et de métriques :

| Endpoint | Résultat |
|---|---|
| `GET /actuator/health` | État synthétique du service, sans divulguer les détails internes |
| `GET /actuator/health/liveness` | Sonde de vie |
| `GET /actuator/health/readiness` | Sonde de disponibilité |
| `GET /actuator/info` | Nom, description et version du microservice |
| `GET /actuator/metrics` | Noms des métriques disponibles |
| `GET /actuator/metrics/{nom}` | Valeurs détaillées d'une métrique, par exemple `jvm.memory.used` |

Exemples pour chacune des instances :

```text
http://localhost:8081/actuator/health
http://localhost:8081/actuator/info
http://localhost:8081/actuator/metrics
http://localhost:8087/actuator/health
```

Les endpoints `env`, `beans`, `configprops` et `loggers` ne sont pas exposés afin de ne pas publier de configuration ou de détails internes inutilement.

## Tests

```bash
./mvnw test        # Tests sans infrastructure requise (H2 en mémoire, RabbitMQ simulé)
```

Couvrent : chaque endpoint et chaque code de statut du tableau, le format d'erreur, la recherche par rayon, les gardes (bornes incluses, doublons), la publication de l'événement (y compris broker en panne), la sérialisation JSON de l'événement, les horaires, le jeu de démonstration, et les droits de chaque rôle (`PharmacySecurityTest`).

## Limites connues (à traiter plus tard)

- **Suppression** : supprimer une pharmacie ne prévient pas les autres services (pas de clé étrangère inter-bases) ; leurs `pharmacyId` deviennent orphelins.
- **Événement** : pas de file de reprise si RabbitMQ est indisponible au moment de la publication.
