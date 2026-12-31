# Atelier RabbitMQ — workflows Pharmap

Ce guide couvre les intégrations réalisées pour le membre MS2 (`drug-catalog-service`) et le microservice partagé (`notification-service`). Les appels synchrones passent par Eureka/OpenFeign; les événements du catalogue sont publiés sur RabbitMQ. Pour les appels HTTP depuis Postman, utilisez le Gateway (`http://localhost:8080`).

## 1. Démarrer l'infrastructure et les services

Depuis la racine du dépôt, démarrer les bases nécessaires et le broker:

```powershell
docker compose up -d keycloak mysql-drugcatalog mysql-stock mysql-pharmacy mongodb rabbitmq
```

Attendre que `docker compose ps keycloak` indique `healthy`, puis démarrer Eureka et les microservices. Chaque microservice doit apparaître dans Eureka avant le test. Les appels Postman décrits ici utilisent un bearer JWT; voir [10-keycloak-security.md](10-keycloak-security.md) pour obtenir le jeton et le configurer dans la collection.

```powershell
cd Backend\eureka-server
.\mvnw.cmd spring-boot:run
```

```powershell
cd Backend\drug-catalog-service
$env:DB_URL = 'jdbc:mysql://localhost:3308/pharmap_drugcatalog?createDatabaseIfNotExist=true&serverTimezone=UTC'
$env:DB_USER = 'pharmap'
$env:DB_PASSWORD = 'pharmap'
.\mvnw.cmd spring-boot:run
```

```powershell
cd Backend\stock-service
.\mvnw.cmd spring-boot:run
```

```powershell
cd Backend\pharmacy-service
.\mvnw.cmd spring-boot:run
```

```powershell
cd Backend\notification-service
.\mvnw.cmd spring-boot:run
```

Enfin, démarrer `Backend\api-gateway` avec `.\mvnw.cmd spring-boot:run`. Le Gateway écoute sur le port 8080. Les ports par défaut des services sont Pharmacy 8081, Drug Catalog 8082, Stock 8083, Notification 8086. Les exemples ci-dessous utilisent uniquement le Gateway, pas les ports des microservices. Les paramètres MySQL Drug Catalog ci-dessus correspondent au `docker-compose.yml`; Pharmacy et Stock sont déjà configurés pour leurs ports Docker respectifs (3307 et 3309) et l'utilisateur `pharmap`. MongoDB utilise `MONGO_URI`; RabbitMQ utilise `RABBITMQ_HOST`, `RABBITMQ_USER` et `RABBITMQ_PASSWORD`.

Avant de lancer Drug Catalog, ajouter une valeur privee `PHARMAP_TOKEN_ENCRYPTION_KEY` (cle Base64 de 32 octets) a sa configuration IntelliJ; la procedure est dans le guide Keycloak. Les mutations publiees via outbox exigent cette cle.

Console RabbitMQ: `http://localhost:15672` (identifiants locaux par défaut `guest` / `guest`). Après le démarrage du service Notification, vérifier les files `notification.drug-catalog.events` et `notification.drug-catalog.events.dlq`.

## 2. Préparer les données métier avec Postman

Créer d'abord une pharmacie active:

```http
POST http://localhost:8080/api/pharmacies
Content-Type: application/json
```

```json
{
  "name": "Pharmacie Centre",
  "city": "Tunis",
  "address": "10 avenue Habib Bourguiba",
  "phone": "70123456",
  "active": true
}
```

Noter l'`id` retourné comme `pharmacyId`. Si `active` est omis, la pharmacie est active par défaut.

Créer deux médicaments depuis **Drug Catalog**:

```http
POST http://localhost:8080/api/drugs
Content-Type: application/json
```

```json
{
  "brandName": "Paracetamol Demo",
  "dci": "Paracetamol",
  "form": "Tablet",
  "dosage": "500mg",
  "laboratory": "Demo Lab",
  "requiresPrescription": false,
  "price": 5.00,
  "categoryId": null
}
```

Créer un deuxième médicament avec le même DCI et une marque différente; noter les deux identifiants `drugId` et `equivalentDrugId`. Le modèle de requête actuel utilise les mêmes noms de champs dans les deux appels.

Définir la quantité à zéro pour démarrer le scénario d'alerte:

```http
PUT http://localhost:8080/api/stocks/pharmacies/{{pharmacyId}}/drugs/{{drugId}}
Content-Type: application/json
```

```json
{ "quantity": 0 }
```

Les variables `{{pharmacyId}}` et `{{drugId}}` sont à remplacer par les IDs réellement retournés. Pour les exemples suivants, créer des variables Postman ou remplacer les valeurs à la main.

## 3. Tester les workflows synchrones Drug Catalog

### 3.1 Total d'inventaire

```http
GET http://localhost:8080/api/drugs/{{drugId}}/inventory
```

La réponse inclut le médicament, les quantités par pharmacie et leur total. Le Drug Catalog appelle Stock via Feign/Eureka.

### 3.2 Pharmacies avec disponibilité

Mettre une quantité positive (`12`) avec le `PUT` Stock ci-dessus, puis appeler:

```http
GET http://localhost:8080/api/drugs/{{drugId}}/pharmacies?city=Tunis
```

La réponse ne contient que les quantités positives appartenant à des pharmacies actives. Cette opération agrège Stock et Pharmacy.

### 3.3 Candidats de réapprovisionnement

```http
GET http://localhost:8080/api/drugs/replenishment-candidates?threshold=5
```

Le résultat additionne les quantités de toutes les pharmacies actives dans le référentiel Stock (il ne filtre pas sur une ville) puis retourne les médicaments disponibles dont le total est inférieur ou égal au seuil.

### 3.4 Équivalents génériques en stock

Déclarer l'équivalence:

```http
POST http://localhost:8080/api/drugs/{{drugId}}/equivalents
Content-Type: application/json
```

```json
{ "equivalentDrugId": {{equivalentDrugId}} }
```

Mettre une quantité positive du générique dans une pharmacie active, puis:

```http
GET http://localhost:8080/api/drugs/{{drugId}}/equivalents/availability?city=Tunis
```

Cette recherche combine les équivalences du catalogue, l'inventaire Stock et les pharmacies actives; elle trie les résultats par prix.

## 4. Tester les deux workflows synchrones Notification

Remettre la quantité du médicament de base à zéro dans toutes les pharmacies actives de Tunis. Créer ensuite une alerte:

```http
POST http://localhost:8080/api/alerts
Content-Type: application/json
```

```json
{
  "drugId": {{drugId}},
  "city": "Tunis",
  "radiusKm": 10
}
```

L'identite du patient est prise dans le `sub` du jeton, pas dans la requete. La réponse `201` contient l'ID de l'alerte. Si du stock est déjà disponible dans cette ville, la création renvoie `409 Conflict`. Cette validation consulte Catalog, Pharmacy et Stock.

Évaluer l'alerte:

```http
GET http://localhost:8080/api/alerts/{{alertId}}/evaluation
```

Quand la quantité reste à zéro, le statut est `WAITING_FOR_RESTOCK`. Après avoir défini une quantité positive pour cette pharmacie, répéter le GET: le statut devient `AVAILABLE_NOW` et inclut la quantité trouvée. Un médicament retiré du marché donne `DRUG_WITHDRAWN`. La ville est comparée exactement; `radiusKm` n'est pas encore utilisé pour calculer une distance géographique.

## 5. Tester les fonctionnalités asynchrones RabbitMQ

Le Drug Catalog écrit chaque événement dans `event_outbox` dans la même transaction que la modification métier. Le publisher envoie les messages persistants à l'échange topic durable `pharmap.events`, attend la confirmation du broker et retente les publications échouées. Le service Notification consomme `drug.#`, enregistre les événements dans MongoDB (`events_log`) et crée des notifications avec des IDs déterministes pour éviter les doublons.

Exécuter ces opérations en gardant l'alerte active:

1. **Baisse de prix** — `PUT /api/drugs/{{drugId}}` avec un prix inférieur à l'ancien. L'abonné reçoit une notification de type `PRICE_DROP`. Une hausse de prix est journalisée mais ne génère pas d'alerte de baisse.
2. **Équivalence générique déclarée** — si elle n'est pas déjà déclarée, `POST /api/drugs/{{drugId}}/equivalents` avec l'ID du générique. L'abonné reçoit une notification de type `GENERIC_AVAILABLE` indiquant que l'équivalent a été ajouté au catalogue.
3. **Retrait du marché** — `PATCH /api/drugs/{{drugId}}/withdraw`. L'abonné reçoit `DRUG_WITHDRAWN`. Le retrait n'est publié qu'à la transition vers l'état retiré.
4. **Création de médicament** — `POST /api/drugs` publie `drug.created`; le consommateur journalise cet événement dans MongoDB, sans notification car aucun abonné ne peut exister pour un nouvel ID avant sa création.

Lire les notifications:

```http
GET http://localhost:8080/api/notifications/me
```

Les erreurs de traitement sont retentées trois fois, puis envoyées vers `notification.drug-catalog.events.dlq` plutôt que rejetées silencieusement. Les livraisons dupliquées sont ignorées grâce à l'ID d'événement. Les tests unitaires couvrent le filtrage de disponibilité, l'agrégation des stocks, la validation des alertes et la création d'une notification sur baisse de prix.
