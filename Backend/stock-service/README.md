# stock-service

**MS3 · Stock par pharmacie** : responsable : **Mohamed Rayen Souayah**

| | |
|---|---|
| Port | `8083` |
| Base de données | MySQL (`pharmap_stock`) : port hôte 3309, conteneur `mysql-stock` |
| Swagger UI | http://localhost:8083/swagger-ui.html |

## Responsabilités
- Connaître la quantité disponible de chaque médicament dans chaque pharmacie.
- Bloquer, libérer et confirmer le retrait d'unités pour une réservation, sans jamais sur-réserver (verrou optimiste).
- Rendre ces opérations idempotentes (rejeu sans effet) et libérer automatiquement les blocages expirés.
- Publier fiablement les ruptures, stocks bas et retours en stock (outbox transactionnel).

## Entités
- **StockItem** : id, pharmacyId, drugId, quantity, reservedQuantity, lowStockThreshold, version, lastUpdated
- **StockMovement** : id, stockItemId, type (IN | OUT | HOLD | RELEASE), quantity, reservationId, note, createdAt
- **StockHold** : id, reservationId (unique), stockItemId, quantity, status (ACTIVE | CONFIRMED | RELEASED | EXPIRED), createdAt, expiresAt, resolvedAt
- **OutboxEvent** : id, routingKey, payload, createdAt, publishedAt, attempts

**Choix de la base :** Mises à jour fréquentes et concurrentes : transactions ACID et verrouillage optimiste (@Version) pour ne jamais réserver deux fois la même boîte.

## Diagramme de classes

```mermaid
classDiagram
  direction LR
  class StockItem {
    +id: Long
    +pharmacyId: Long
    +drugId: Long
    +quantity: int
    +reservedQuantity: int
    +lowStockThreshold: int
    +version: long
    +lastUpdated: Instant
    +available() int
    +level() StockLevel
  }
  class StockMovement {
    +id: Long
    +stockItemId: Long
    +type: MovementType
    +quantity: int
    +reservationId: Long
    +note: String
    +createdAt: Instant
  }
  class StockHold {
    +id: Long
    +reservationId: Long
    +stockItemId: Long
    +quantity: int
    +status: HoldStatus
    +createdAt: Instant
    +expiresAt: Instant
    +resolvedAt: Instant
  }
  class OutboxEvent {
    +id: Long
    +routingKey: String
    +payload: String
    +createdAt: Instant
    +publishedAt: Instant
    +attempts: int
  }
  class MovementType {
    <<enumeration>>
    IN
    OUT
    HOLD
    RELEASE
  }
  class StockLevel {
    <<enumeration>>
    OUT_OF_STOCK
    LOW
    AVAILABLE
  }
  class HoldStatus {
    <<enumeration>>
    ACTIVE
    CONFIRMED
    RELEASED
    EXPIRED
  }
  StockItem "1" *-- "*" StockMovement : journal
  StockItem "1" *-- "*" StockHold : blocages
  StockMovement ..> MovementType
  StockItem ..> StockLevel
  StockHold ..> HoldStatus
```

> pharmacyId et drugId référencent pharmacy-service et drug-catalog-service : aucune clé étrangère inter-bases. OutboxEvent est écrit dans la même transaction que le stock, puis publié vers RabbitMQ.

## Contrat d'API

| Méthode | URI | Codes de réponse | Description | Accès |
|---|---|---|---|---|
| GET | `/api/stocks?drugId=&minQuantity=` | 200, 400 | Pharmacies ayant le médicament, les mieux fournies d'abord | public |
| GET | `/api/stocks/pharmacy/{pharmacyId}?level=` | 200, 400 | Stock d'une pharmacie (filtre OUT_OF_STOCK, LOW, AVAILABLE) | PHARMACIST |
| GET | `/api/stocks/pharmacy/{pharmacyId}/summary` | 200 | Tableau de bord : ruptures, stocks bas, articles à traiter | PHARMACIST |
| POST | `/api/stocks/check-availability` | 200, 400, 404, 503 | Vérifier une quantité avant achat, sans bloquer le stock | public |
| PUT | `/api/stocks/{pharmacyId}/{drugId}` | 200, 400, 404, 409, 503 | Fixer la quantité (crée l'article si besoin) | PHARMACIST |
| DELETE | `/api/stocks/{id}` | 204, 404, 409 | Supprimer un article sans réservation ni mouvement; l'historique est conservé | ADMIN |
| POST | `/api/stocks/hold` | 200, 400, 404, 409 | Bloquer des unités (idempotent sur reservationId) | connecté |
| POST | `/api/stocks/release` | 200, 400, 404, 409 | Libérer un blocage (idempotent) | connecté |
| POST | `/api/stocks/confirm` | 200, 400, 404, 409 | Confirmer le retrait en pharmacie | PHARMACIST |
| GET | `/api/stocks/{id}/movements?limit=` | 200, 404 | Historique des mouvements d'un article | PHARMACIST |

Exemple de vérification avant achat :

```http
POST /api/stocks/check-availability
Content-Type: application/json

{"pharmacyId": 1, "drugId": 10, "quantity": 2}
```

Le résultat contient `availableQuantity` (unités non réservées) et `sufficient`. Cette
vérification est sans effet de bord : elle ne crée pas de réservation; `reservation-service`
utilise ensuite `/hold` pour bloquer atomiquement la quantité.

### Homework — communications synchrones

| Fonction métier Stock | Appels synchrones | Résultat |
|---|---|---|
| Rechercher les pharmacies qui peuvent fournir un médicament (`GET /api/stocks?drugId=`) | Drug Catalog | Refuse les références de médicament inconnues avant la recherche locale |
| Consulter l'inventaire d'une pharmacie (`GET /api/stocks/pharmacy/{id}`) | Pharmacy | Vérifie la pharmacie avant de retourner son inventaire |
| Mettre à jour un article (`PUT /api/stocks/{pharmacyId}/{drugId}`) | Pharmacy + Drug Catalog | N'enregistre jamais de stock pour des références invalides |
| Vérifier une demande d'achat (`POST /api/stocks/check-availability`) | Pharmacy + Drug Catalog | Valide les deux références puis compare la quantité demandée à la quantité réellement disponible |

Chaque appel OpenFeign est protégé par Resilience4j : un 404 distant devient un 404 métier;
un timeout ou une panne devient 503 et n'écrit aucune donnée.

### Événements

| Sens | Événement (routing key) | Signification |
|---|---|---|
| publie | `stock.replenished` | Un médicament est de nouveau disponible dans une pharmacie |
| publie | `stock.out` | Un médicament est en rupture dans une pharmacie |
| publie | `stock.low` | La disponibilité passe sous le seuil d'alerte |
| consomme | `reservation.cancelled` | Libérer la quantité bloquée |
| consomme | `reservation.expired` | Libérer la quantité bloquée (réservation non retirée) |

Exemple de charge utile : `{ "type": "stock.replenished", "pharmacyId": 1, "drugId": 10, "available": 8, "lowStockThreshold": 5 }`

### Homework — trois scénarios asynchrones

1. **Retour en stock** : l'approvisionnement ou la libération d'une réservation fait passer la
   disponibilité de zéro à une valeur positive; `stock.replenished` permet au service de
   notification d'alerter les patients abonnés.
2. **Réapprovisionnement préventif** : le franchissement à la baisse du seuil produit
   `stock.low`, pour que les notifications/tableaux de bord signalent une action au pharmacien.
3. **Rupture** : la dernière unité disponible réservée produit `stock.out`, afin de retirer
   l'offre des résultats de recherche et d'informer les systèmes abonnés.

Ces transitions sont écrites dans l'outbox dans la même transaction que le stock. Le relais
les publie en ordre vers RabbitMQ; si le broker est indisponible, elles restent en attente.
En sens inverse, `reservation.cancelled` et `reservation.expired` libèrent les unités retenues;
un mécanisme d'expiration planifié protège aussi le stock si un événement ne parvient jamais.

## Interactions
- **Appelle (OpenFeign)** : `pharmacy-service` (vérifier qu'une pharmacie existe) ; `drug-catalog-service` (vérifier qu'un médicament existe)
- **Appelé par** : `reservation-service`
- **Publie** : `stock.replenished`, `stock.out`, `stock.low`
- **Consomme** : `reservation.cancelled`, `reservation.expired`
- **En cas de panne** : Si Pharmacy ou Drug-Catalog est indisponible : 503 + circuit breaker, aucune écriture. Si RabbitMQ est indisponible : l'événement est conservé (outbox simple) et republié au retour.

### Synchrone : Reservation bloque du stock

```mermaid
sequenceDiagram
  participant P0 as reservation-service
  participant P1 as stock-service
  P0->>P1: POST /stocks/hold {res: 100, qty: 2}
  P1-->>P0: 200 ACTIVE
  P0->>P1: POST /stocks/hold {res: 100} (rejeu)
  P1-->>P0: 200 replayed: true
  P0->>P1: POST /stocks/hold {qty: 99}
  P1-->>P0: 409 {available: 6}
```

### Asynchrone : expiration puis retour en stock

```mermaid
sequenceDiagram
  participant P0 as reservation
  participant P1 as RabbitMQ
  participant P2 as stock-service
  participant P3 as notification
  P0-)P1: reservation.expired
  P1-)P2: libère 2 unités
  P2-)P1: stock.replenished
  P1-)P3: alerte aux abonnés
```

## Lancer le service

```bash
# 1. Démarrer la base et le broker (depuis la racine du dépôt)
docker compose up -d mysql-stock rabbitmq
# 2. Démarrer le service (ou depuis l'IDE)
cd Backend/stock-service
./mvnw spring-boot:run
```

Le service démarre même sans Eureka ni Config Server (ils sont optionnels en local).

### Sans Docker : scénario intégré avec XAMPP

Démarrer **MySQL** dans le panneau XAMPP (port 3306, utilisateur `root` sans mot de passe),
Eureka sur `8761`, puis Pharmacy et Drug Catalog avec leur profil `xampp`. Ensuite :

```powershell
cd Backend\stock-service
mvn spring-boot:run "-Dspring-boot.run.profiles=xampp"
```

Ce profil conserve Eureka et la validation synchrone des IDs. Dans Swagger, créer d'abord une
pharmacie et un médicament, puis utiliser les IDs générés dans
`PUT /api/stocks/{pharmacyId}/{drugId}`. RabbitMQ reste désactivé pour ce scénario local.

Le profil `xampp` crée la base `pharmap_stock` et ses tables au premier démarrage, désactive Eureka, le Config Server et RabbitMQ (les événements sont alors journalisés), et ne vérifie pas pharmacie/médicament auprès des autres services. Pour changer de port : `SERVER_PORT=8093`.

### Tests

```bash
./mvnw test    # sans XAMPP ni RabbitMQ (H2 en mémoire)
```

Ils couvrent notamment : aucune sur-réservation avec 25 blocages simultanés sur 10 unités, blocages rejoués sans effet, codes HTTP du contrat, circuit breaker qui s'ouvre quand un service est en panne, événements conservés quand le broker est indisponible.

## Sécurité Keycloak (Homework S9)

Le service vérifie lui-même chaque jeton (signature, expiration, `iss`), puis le rôle et la pharmacie.
Un `ADMIN` a aussi tous les droits d'un `PHARMACIST`, qui ne gère que sa pharmacie (claim `pharmacyId`).
Les appels protégés répondent `401` sans jeton et `403` si le rôle ne suffit pas.

Détails, comptes de démonstration et tests : [Documentation/10-securite-keycloak-stock.md](../../Documentation/10-securite-keycloak-stock.md).

## Conteneurisation (Homework S8)

Le service, sa base, RabbitMQ, les deux Eureka, la Gateway et le front se lancent depuis la racine du dépôt :

```powershell
docker compose -f docker-compose.stock.yml up -d --build
```

Détails, publication sur Docker Hub et scénario de validation : [Documentation/09-dockerisation-stock.md](../../Documentation/09-dockerisation-stock.md).

## Atelier 1 — Découverte Eureka

Le service utilise la dépendance Eureka Client déjà présente dans le `pom.xml`, s'enregistre sous `stock-service` et récupère le registre. Son port Pharmap reste **8083** (`SERVER_PORT` permet de le modifier). Si `EUREKA_URL` n'est pas défini, il contacte les serveurs `http://localhost:8761/eureka/` et `http://localhost:8762/eureka/`.

### Démarrer deux serveurs Eureka en pair

Depuis la racine du dépôt, ouvrir **deux terminaux PowerShell**. Le serveur historique reste disponible seul sur 8761 avec les valeurs par défaut. Pour le mode pair, chaque serveur s'enregistre auprès de l'autre :

```powershell
# Terminal 1 : nœud Eureka sur 8761
Set-Location Backend\eureka-server
$env:SERVER_PORT = '8761'
$env:EUREKA_REGISTER_WITH_EUREKA = 'true'
$env:EUREKA_FETCH_REGISTRY = 'true'
$env:EUREKA_SELF_URL = 'http://localhost:8761/eureka/'
$env:EUREKA_PEER_URL = 'http://localhost:8762/eureka'
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal 2 : nœud Eureka sur 8762
Set-Location Backend\eureka-server
$env:SERVER_PORT = '8762'
$env:EUREKA_REGISTER_WITH_EUREKA = 'true'
$env:EUREKA_FETCH_REGISTRY = 'true'
$env:EUREKA_SELF_URL = 'http://localhost:8762/eureka/'
$env:EUREKA_PEER_URL = 'http://localhost:8761/eureka'
.\mvnw.cmd spring-boot:run
```

Les tableaux de bord sont [Eureka 1](http://localhost:8761) et [Eureka 2](http://localhost:8762). Les deux URL de pair sont configurables par variables d'environnement afin que le lancement solo existant continue de fonctionner.

### Démarrer et dupliquer Stock Service

Démarrer MySQL puis Eureka, puis dans un troisième terminal :

```powershell
docker compose up -d mysql-stock
Set-Location Backend\stock-service
.\mvnw.cmd spring-boot:run
```

Pour la seconde instance, lancer le même service dans un autre terminal avec un port libre :

```powershell
Set-Location Backend\stock-service
$env:SERVER_PORT = '8087'
.\mvnw.cmd spring-boot:run
```

Les deux instances gardent le même nom Eureka `STOCK-SERVICE`; l'identifiant inclut le port (`stock-service:8083` et `stock-service:8087`). Le port 8086 est déjà utilisé par `notification-service` dans l'architecture Pharmap. Les deux Eureka doivent afficher `STOCK-SERVICE` avec ses deux instances `UP`. Les autres microservices qui ne ciblent que 8761 sont propagés au second nœud par réplication Eureka.

**Capture pour la remise :** ouvrir les deux tableaux de bord, vérifier `STOCK-SERVICE` et les ports 8083/8087, puis prendre une capture d'écran. Ajouter la capture au README d'équipe et la déposer sur Blackboard. Cliquer sur une instance doit ouvrir son endpoint `/actuator/info`.

## Atelier 2 — Observabilité Actuator

`spring-boot-starter-actuator` est déjà présent. La configuration n'expose que `health`, `info` et `metrics`. L'indicateur de santé de la base MySQL est fourni par Spring Boot; `eureka.client.healthcheck.enabled=true` transmet l'état Actuator à Eureka. Aucune sonde artificielle n'est ajoutée.

| Endpoint | URL par défaut | Utilité |
|---|---|---|
| Santé détaillée | http://localhost:8083/actuator/health | État du service et composants, notamment MySQL |
| Informations | http://localhost:8083/actuator/info | Nom, description, version et responsable |
| Liste des métriques | http://localhost:8083/actuator/metrics | Noms des métriques disponibles |
| Mémoire JVM | http://localhost:8083/actuator/metrics/jvm.memory.used | Valeur de mémoire utilisée |
| Requêtes HTTP | http://localhost:8083/actuator/metrics/http.server.requests | Nombre et durée des requêtes HTTP reçues |

Après avoir appelé l'API ou les endpoints de santé/info, `http.server.requests` doit avoir des mesures. Si le service tourne sur un autre port, remplacer `8083` par ce port (par exemple `8087`). Une base arrêtée doit apparaître `DOWN` dans le détail de santé; redémarrer MySQL pour rétablir `UP`.

**Sécurité :** les endpoints de santé détaillée, d'information et de métriques sont exposés sans authentification dans la configuration locale actuelle. Les endpoints de contrôle tels que `env`, `beans`, `loggers` et `shutdown` ne sont pas exposés. Garder ces endpoints derrière un réseau de confiance ou une authentification avant tout déploiement public; ne pas publier les détails de santé en production sans contrôle d'accès.

**Captures Actuator :** capturer `/actuator/health`, `/actuator/info` et `/actuator/metrics` (et, si demandé, les métriques JVM/requêtes) après démarrage. Vérifier que les réponses sont `UP`, contiennent les informations Stock Service et listent les métriques réelles.

### Dépannage

- **Serveur Eureka indisponible / pas d'inscription :** vérifier qu'Eureka répond sur 8761/8762, les logs de connexion Eureka et `EUREKA_URL`. Pour un seul serveur local, définir `EUREKA_URL` vers sa seule adresse ou démarrer les deux nœuds.
- **Un seul serveur Eureka voit les services :** vérifier `EUREKA_REGISTER_WITH_EUREKA`, `EUREKA_FETCH_REGISTRY`, `EUREKA_PEER_URL` et `EUREKA_SELF_URL` pour chacun des nœuds. L’URL propre doit utiliser son port (`8761` ou `8762`), puis attendre la réplication.
- **Santé 503 juste après le démarrage :** attendre le prochain rafraîchissement du registre Eureka (jusqu’à 30 secondes), puis vérifier que `STOCK-SERVICE` apparaît `UP` sur les deux nœuds. La sonde de santé inclut Eureka et MySQL.
- **Mauvais port / conflit :** arrêter le processus occupant le port ou lancer l'instance avec `SERVER_PORT` libre. Ne pas utiliser 8086, réservé à `notification-service`.
- **Endpoint Actuator introuvable :** vérifier le port et ouvrir `/actuator` pour voir la liste des liens exposés; seuls `health`, `info` et `metrics` sont disponibles.
- **`/actuator/health` retourne `DOWN` :** lire le détail du composant `db`, puis démarrer MySQL avec `docker compose up -d mysql-stock` et vérifier `DB_URL`, `DB_USER` et `DB_PASSWORD`.
- **Métrique HTTP absente :** envoyer d'abord une requête HTTP à Stock Service, puis recharger `/actuator/metrics/http.server.requests`.

### Explication pour la présentation

- **Eureka** est l'annuaire de l'architecture : chaque microservice y annonce son nom, son adresse et son port, puis renouvelle régulièrement sa présence. Stock Service utilise Eureka pour être trouvé par les autres services sans coder leurs adresses IP/ports dans leurs appels.
- **Deux instances Stock Service** ont le même nom mais des ports différents. Eureka les regroupe sous `STOCK-SERVICE`, ce qui rend le service scalable et permet aux clients compatibles de choisir une instance disponible.
- **Actuator** fournit des URL de diagnostic prêtes à utiliser : `health` indique si le service et ses dépendances fonctionnent, `info` identifie le service, et `metrics` donne des mesures comme la mémoire ou le volume/durée des requêtes.
- **Démonstration :** ouvrir les deux dashboards et montrer les deux instances Stock Service; ensuite ouvrir les trois endpoints Actuator et expliquer ce que chaque réponse apprend sur l'état et l'activité du service.
