# Atelier API Gateway

## Acces centralise

Les appels fonctionnels passent par `http://localhost:8080`. Le portail Swagger agrege est disponible sur `http://localhost:8080/swagger-ui.html`; selectionnez le microservice dans la liste en haut a droite. Les specifications OpenAPI proxifiees par le Gateway sont accessibles aux chemins `/pharmacy/v3/api-docs`, `/drug-catalog/v3/api-docs`, `/stock/v3/api-docs`, `/prescription/v3/api-docs`, `/reservation/v3/api-docs` et `/notification/v3/api-docs`. Chaque specification declare un serveur relatif (`/`), de sorte que Swagger UI appelle le meme hote que le portail: quand il est ouvert par le Gateway, les operations "Try it out" utilisent le port `8080`, et non le port direct d'un microservice.

Le Gateway est enregistre dans Eureka sous `API-GATEWAY`. Il decouvre les services par leur nom (`lb://...`); les instances ne sont pas adressees par leur port dans les routes.

## Strategies de repartition

- `drug-catalog-service` utilise `RandomLoadBalancer`. Lancer deux instances (8082 et 8092) pour observer le choix aleatoire dans les logs du Gateway.
- `pharmacy-service` utilise un load balancer deterministe par priorite, distinct de Round Robin et Random. Les priorites sont lues dans les metadonnees Eureka (`priority`); la plus petite valeur gagne, avec l'URI comme departage stable. Lancer deux instances (8081 avec priorite 10 et 8091 avec priorite 20) pour verifier que le trafic va toujours a 8081 tant que cette instance est disponible.
- Les autres services gardent la strategie Round Robin par defaut.

Les deux instances doivent etre enregistrees dans Eureka avant de comparer les strategies. La priorite ne garantit pas une distribution equitable: elle privilegie volontairement l'instance ayant la plus petite priorite.

## Lancement local (PowerShell)

### Depuis IntelliJ IDEA

Ouvrir la racine du depot comme projet IntelliJ, puis recharger les projets Maven si IntelliJ le demande. Les configurations Spring Boot partagees du dossier `.run/` doivent apparaitre dans le menu Run. Si elles ne s'affichent pas, ouvrir **Run > Edit Configurations**, puis recharger le projet Maven.

Pour lancer et consulter le Gateway, demarrer au minimum, dans cet ordre, chacun dans sa propre configuration :

1. `EurekaServerApplication` (port 8761).
2. `DrugCatalogServiceApplication` (port 8082; MySQL doit etre demarre).
3. `ApiGatewayApplication` (port 8080).

**Liberer le port 8080 avant de lancer le Gateway.** XAMPP peut demarrer son propre Tomcat sur ce port; si c'est le cas, le navigateur affichera la page Apache Tomcat et non le Gateway. Arreter uniquement le module **Tomcat** dans le panneau XAMPP, sans arreter MySQL. Verifier avec `Get-NetTCPConnection -LocalPort 8080 -State Listen`; le port doit etre libre avant le demarrage du Gateway.

Les autres configurations partagees sont `PharmacyServiceApplication` (8081), `StockServiceApplication` (8083), `PrescriptionServiceApplication` (8084), `ReservationServiceApplication` (8085) et `NotificationServiceApplication` (8086). Elles facilitent le demarrage des six definitions Swagger. Les services JPA ont besoin d'une base MySQL disponible et de variables `DB_URL`, `DB_USER`, `DB_PASSWORD` correctes; `notification-service` necessite MongoDB pour ses operations metier. Pour lancer une deuxieme instance du catalogue, creer une configuration IntelliJ distincte avec `SERVER_PORT=8092`. Pour Pharmacy, definir `SERVER_PORT=8091` et `INSTANCE_PRIORITY=20` pour la deuxieme instance (la premiere utilise priorite 10). Les clients Eureka des configurations partagees pointent vers `http://localhost:8761/eureka`; les six definitions Swagger ne repondent que si le microservice correspondant est demarre et enregistre. Les routes `/api/*/status` sont des controles de joignabilite pour les services sans endpoints metier implementes; elles ne valident pas leurs bases de donnees.

### Depuis PowerShell

Depuis la racine du depot, demarrer les dependances necessaires aux services (MySQL, MongoDB et RabbitMQ), puis ouvrir un terminal pour chaque processus :

```powershell
# 1. Eureka 1
cd Backend\eureka-server
.\mvnw.cmd spring-boot:run
```

```powershell
# 2. Eureka 2
cd Backend\eureka-server
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=eureka2"
```

```powershell
# 3. Instance 1 du drug-catalog-service
cd Backend\drug-catalog-service
$env:SERVER_PORT = '8082'
.\mvnw.cmd spring-boot:run
```

```powershell
# 4. Instance 2 du drug-catalog-service (meme base de donnees)
cd Backend\drug-catalog-service
$env:SERVER_PORT = '8092'
.\mvnw.cmd spring-boot:run
```

```powershell
# 5. Instance 1 de pharmacy-service
cd Backend\pharmacy-service
$env:SERVER_PORT = '8081'
$env:INSTANCE_PRIORITY = '10'
.\mvnw.cmd spring-boot:run
```

```powershell
# 6. Instance 2 de pharmacy-service (meme base, poids superieur)
cd Backend\pharmacy-service
$env:SERVER_PORT = '8091'
$env:INSTANCE_PRIORITY = '20'
.\mvnw.cmd spring-boot:run
```

Demarrer ensuite les autres services (stock 8083, prescription 8084, reservation 8085, notification 8086), puis le Gateway :

```powershell
cd Backend\api-gateway
.\mvnw.cmd spring-boot:run
```

Verifier Eureka sur `http://localhost:8761/` : les applications `API-GATEWAY`, `DRUG-CATALOG-SERVICE` (deux instances) et `PHARMACY-SERVICE` (deux instances) doivent etre visibles. Demarrer et configurer les bases correspondant aux variables `DB_URL`, `DB_USER`, `DB_PASSWORD` et `MONGO_URI` de chaque service avant leur lancement. Pour un reseau local qui n'utilise pas le port MySQL par defaut, definir `DB_URL` pour chaque terminal.

## Test Postman via le Gateway

Importer [Pharmap-API-Gateway.postman_collection.json](./Postman/Pharmap-API-Gateway.postman_collection.json) dans Postman, obtenir un jeton Keycloak puis le coller dans la variable `accessToken` (procedure dans [10-keycloak-security.md](10-keycloak-security.md)). Les six requetes GET utilisent `{{baseUrl}}` (par defaut `http://localhost:8080`) et couvrent un endpoint de chaque service. Les services sans endpoints metier exposes utilisent `/api/{service}/status`, un controle de routage qui confirme le nom du service repondu. Avec un bearer token valide, la reponse attendue est HTTP 200; sans token, l'API retourne `401`. Le GET du catalogue appelle `/api/drugs`.

Les services doivent etre enregistres dans Eureka avant d'envoyer les requetes. Un 503 du Gateway indique generalement qu'aucune instance saine du service cible n'est disponible; verifier Eureka et les logs du service. Les routes et endpoints sont documentes dans [05-api-rest.md](./05-api-rest.md).

## Test du Circuit Breaker

Le circuit breaker protege les routes `/api/drugs/**` et `/api/categories/**`. Sa fenetre de demonstration est de quatre appels, avec ouverture a partir de 50 % d'echecs. Le timeout d'une requete est de 10 secondes pour laisser le temps aux appels de catalogue de repondre pendant les sondes Half-Open. Avec le Gateway, Eureka et une instance du catalogue en marche, arreter le processus `drug-catalog-service`, puis envoyer au moins quatre fois `GET http://localhost:8080/api/drugs`. La route retourne le fallback JSON avec HTTP 503 (`service`, `message`, `degraded: true`); les logs Resilience4j indiquent le passage a l'etat OPEN. Redemarrer le catalogue; apres les 10 secondes d'attente et des sondes Half-Open reussies, le circuit doit se refermer. La dependance est `spring-cloud-starter-circuitbreaker-reactor-resilience4j`.

## Preuves d'execution

Captures reelles deja disponibles dans `Documentation/Screenshots/` :

- `eureka-gateway-ports.png` : tableau Eureka montrant les services et leurs ports.
- `swagger-ui.png` et `swagger-unified.png` : portail Swagger du Gateway charge, avec le catalogue affiche et les six definitions selectionnables.
- `circuit-breaker-fallback.png` : reponse JSON de fallback capturee apres l'arret du catalogue; le code HTTP 503 a egalement ete verifie par requete.

Preuves encore a capturer : les six captures d'execution Postman (`postman-pharmacy.png`, `postman-drug-catalog.png`, `postman-stock.png`, `postman-prescription.png`, `postman-reservation.png`, `postman-notification.png`) et les captures de logs de repartition (`load-balancing-random.png`, `load-balancing-priority.png`). La collection Postman est preparee; Postman/Newman n'etait pas disponible dans l'environnement, donc les tests HTTP executes pour cette verification ont utilise `curl` et ne sont pas presentes comme des executions Postman.

