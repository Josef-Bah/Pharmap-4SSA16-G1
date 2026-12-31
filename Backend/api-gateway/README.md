# api-gateway

Point d'accès unique de Pharmap : **http://localhost:8080**. Tous les appels passent par la gateway,
qui trouve les microservices dans Eureka (`lb://<nom>`) ; aucun port de microservice n'est utilisé
par les clients.

Équipe : Manel Ouni, Youssef Bahdoudi, Mohamed Rayen Souayah, Mohamed Dhia Rached, Mehdi Ben Moussa.
Cette configuration : Mohamed Dhia Rached.

## Routes

| Chemin | Microservice | Load balancing | Circuit breaker |
|---|---|---|---|
| `/api/pharmacies/**` | pharmacy-service | round robin (défaut) | non |
| `/api/drugs/**`, `/api/categories/**` | drug-catalog-service | **Random** | non |
| `/api/stocks/**` | stock-service | round robin | non |
| `/api/prescriptions/**` | prescription-service | **hachage sur `X-Patient-Id` (rempli depuis le jeton)** | **oui**, fallback `/fallback/prescription-service` |
| `/api/reservations/**` | reservation-service | round robin | non |
| `/api/alerts/**`, `/api/notifications/**` | notification-service | round robin | non |

La gateway s'enregistre dans Eureka (`API-GATEWAY`) et connaît les deux instances d'Eureka (8761 et 8762).

## Load balancing : un algorithme par service

Configuration : `@LoadBalancerClients` dans `ApiGatewayApplication`. Les classes de configuration sont
dans le paquet `tn.esprit.pharmap.lbconfig`, hors du scan de composants : sinon elles
s'appliqueraient à tous les services.

- **Random** (`RandomLoadBalancerConfiguration`), sur drug-catalog-service : chaque requête part vers
  une instance tirée au hasard.
- **Hachage / sticky par patient** (`PatientHashLoadBalancer`), sur prescription-service : l'instance
  est choisie par `hash(X-Patient-Id) mod nombre d'instances`, sur la liste triée par adresse.
  Un patient arrive toujours sur la même instance ; les patients se répartissent sur les instances.
  Sans en-tête, la clé est le chemin de la requête.

Pour le voir, la gateway ajoute l'en-tête de réponse **`X-Pharmap-Instance`** (hôte:port de l'instance
qui a répondu), visible dans Postman (onglet *Headers*).

Il faut au moins deux instances : prescription-service sur 8084 et 8094, drug-catalog-service sur 8082 et 8092.

## Circuit breaker (Resilience4j)

Dépendance `spring-cloud-starter-circuitbreaker-reactor-resilience4j`, filtre sur la route prescription :

```yaml
filters:
  - name: CircuitBreaker
    args:
      name: prescriptionService
      fallbackUri: forward:/fallback/prescription-service
```

`FallbackController` répond **503** avec un message lisible. Réglages (`CircuitBreakerConfig`) : délai
5 s par requête ; sur 10 appels, 50 % d'échecs ouvrent le circuit 10 s ; 3 appels d'essai ensuite.
Test : arrêter prescription-service, appeler `GET /api/prescriptions/me` → 503 immédiat.

## Swagger unifié

**http://localhost:8080/swagger-ui.html**, liste *Select a definition* en haut à droite.
Chaque `/v3/api-docs/<service>` est routé vers le `/v3/api-docs` du service (`SetPath`).
prescription-service utilise `server.forward-headers-strategy: framework` : depuis le portail, *Try it out*
appelle la gateway, pas le port du service.

## Tests

`./mvnw test` : 5 tests (algorithme par hachage : même patient → même instance, ordre d'Eureka sans
effet, répartition, liste vide ; route vers un service arrêté → fallback 503).

## Captures

![Un end point de chaque microservice via la gateway](Documentation/Screenshots/S6_01_gateway_un_endpoint_par_microservice.png)

![Random et hachage](Documentation/Screenshots/S6_02_load_balancing_random_et_hachage.png)

![Swagger unifié](Documentation/Screenshots/S6_03_swagger_unifie_prescription.png)

![Swagger unifié : drug-catalog-service](Documentation/Screenshots/S6_04_swagger_unifie_drug_catalog.png)

![Circuit breaker](Documentation/Screenshots/S6_05_circuit_breaker_fallback.png)

Ports enregistrés dans Eureka : voir [eureka-server](../eureka-server/README.md).
