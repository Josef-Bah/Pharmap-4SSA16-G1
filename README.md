# Pharmap

> Trouvez et réservez vos médicaments dans les pharmacies proches de vous

Projet du module **AWD (Applications Web Distribuées)** : application web en **architecture microservices** (Spring Boot 3, Spring Cloud 2023, Keycloak, Docker). Année universitaire 2026-2027.

---

## 1. Le sujet

En Tunisie, les pénuries de médicaments obligent les patients à faire le tour des pharmacies. Pharmap leur permet de **trouver** un médicament en stock près de chez eux, de le **réserver**, de déposer leur **ordonnance** et d'être **alertés** d'un retour en stock. Les pharmaciens publient leur stock et traitent réservations et ordonnances.

Acteurs : **Patient**, **Pharmacien**, **Administrateur**. Détails : [Documentation/01-sujet-acteurs-fonctionnalites.md](Documentation/01-sujet-acteurs-fonctionnalites.md)

---

## 2. L'équipe

| Membre | Microservice | Base de données |
|---|---|---|
| Manel Ouni | `pharmacy-service` | MySQL |
| **Youssef Bahdoudi** | **`drug-catalog-service` (MS2)** | **MySQL** |
| Mohamed Rayen Souayah | `stock-service` | MySQL |
| Mohamed Dhia Rached | `prescription-service` | MySQL |
| Mehdi Ben Moussa | `reservation-service` | MySQL |
| Groupe | **`notification-service` (commun)** | **MongoDB** |

---

## 3. Architecture globale

| Composant | Technologie | Port(s) |
|---|---|---|
| API Gateway | Spring Cloud Gateway | 8080 |
| **Eureka Server (Instance 1)** | Spring Cloud Netflix Eureka (HA) | **8761** |
| **Eureka Server (Instance 2)** | Spring Cloud Netflix Eureka (HA Peer) | **8762** |
| Config Server | Spring Cloud Config | 8888 |
| Keycloak | Keycloak 26 | 8180 |
| RabbitMQ | RabbitMQ 3.13 | 5672 / 15672 |
| pharmacy-service | Spring Boot · MySQL | 8081 |
| **drug-catalog-service** | Spring Boot · MySQL | **8082** *(et 2ème instance sur **8092**)* |
| stock-service | Spring Boot · MySQL | 8083 |
| prescription-service | Spring Boot · MySQL | 8084 |
| reservation-service | Spring Boot · MySQL | 8085 |
| notification-service | Spring Boot · MongoDB | 8086 |

- Communication **synchrone** : OpenFeign + Resilience4j (circuit breaker, fallback).
- Communication **asynchrone** : RabbitMQ (exchange `pharmap.events`).

---

## 4. Eureka Server – Haute Disponibilité & Enregistrement (Atelier 1)

Deux instances Eureka Server fonctionnent en cluster pair-à-pair (peer-aware) sur les ports **8761** et **8762**.
Le microservice convoité **`DRUG-CATALOG-SERVICE`** est exécuté en **2 instances simultanées** (port 8082 et port 8092).

### Instance Eureka 1 (Port 8761)
![Eureka Dashboard 8761](Documentation/Screenshots/eureka-dashboard-8761.png)

### Instance Eureka 2 (Port 8762)
![Eureka Dashboard 8762](Documentation/Screenshots/eureka-dashboard-8762.png)

---

## 5. Observabilité & Spring Boot Actuator (Atelier 2)

Spring Boot Actuator est intégré avec tous les endpoints exposés (`health`, `info`, `metrics`, `loggers`).
Relié à Eureka (`eureka.client.healthcheck.enabled=true`), l'état de santé réel remonte dans l'annuaire.

### 5.1 Endpoint `/actuator/health` avec HealthIndicator personnalisé
Le microservice expose son état global, la connectivité MySQL et le composant personnalisé `drugCatalog` (affichant le nombre de médicaments disponibles) :
![Actuator Health](Documentation/Screenshots/actuator-health.png)

### 5.2 Endpoint `/actuator/info`
Affiche les métadonnées de l'application et les membres responsables :
![Actuator Info](Documentation/Screenshots/actuator-info.png)

### 5.3 Endpoint `/actuator/metrics`
Expose les métriques du runtime (JVM, mémoire, requêtes HTTP, etc.) :
![Actuator Metrics](Documentation/Screenshots/actuator-metrics.png)

---

## 6. Swagger UI & Contrat d'API (Drug Catalog Service)

Documentation OpenAPI et Swagger UI centralise accessibles via le Gateway sur `http://localhost:8080/swagger-ui.html`. Le portail permet de selectionner les documentations des six microservices :
![Swagger UI](Documentation/Screenshots/swagger-ui.png)

### Endpoints CRUD implémentés (MS2 - Slides 12 & 13)
- `GET /api/drugs?search=&category=` : recherche par mot-clé (nom commercial ou DCI) et filtre catégorie
- `GET /api/drugs/{id}` : détail d'un médicament
- `GET /api/drugs/{id}/equivalents` : liste des génériques équivalents
- `POST /api/drugs` : création d'un médicament
- `PUT /api/drugs/{id}` : mise à jour
- `PATCH /api/drugs/{id}/withdraw` : retrait du marché (`status=WITHDRAWN`, publication de l'événement RabbitMQ `drug.withdrawn`)
- `DELETE /api/drugs/{id}` : suppression
- `POST /api/drugs/{id}/equivalents` : association générique bidirectionnelle
- `GET /api/categories` : liste des catégories thérapeutiques (ATC)
- `POST /api/categories` : création d'une catégorie

## 6.1 Atelier API Gateway

Le Gateway (`http://localhost:8080`) est le point d'entrée unique des API et agrege les documentations des six microservices dans [Swagger UI](http://localhost:8080/swagger-ui.html). Voir [Documentation/08-api-gateway.md](Documentation/08-api-gateway.md) pour le lancement, les tests Eureka/Postman, les strategies Random/Priority et le circuit breaker. La collection Postman est disponible dans [Documentation/Postman/Pharmap-API-Gateway.postman_collection.json](Documentation/Postman/Pharmap-API-Gateway.postman_collection.json).

## 6.2 Atelier RabbitMQ — workflows métier MS2 et service commun

Le `drug-catalog-service` expose des recherches d'inventaire/réapprovisionnement et de génériques en stock via Stock et Pharmacy. Le `notification-service` valide et évalue les alertes en consultant ces microservices, et consomme les événements du catalogue via RabbitMQ. Démarrage des dépendances, exemples Postman et scénarios de notification : [Documentation/09-rabbitmq-workflows.md](Documentation/09-rabbitmq-workflows.md). Les endpoints réellement ajoutés sont listés dans [Documentation/05-api-rest.md](Documentation/05-api-rest.md).

## 6.3 Atelier Keycloak — sécurisation JWT

Le realm `pharmap` est importé automatiquement par Docker Compose. Le Gateway et les six microservices valident les JWT, convertissent les rôles realm en authorities Spring et propagent l'identité dans les appels Feign et les événements RabbitMQ. Les comptes de démonstration, la clé d'encryption à définir dans IntelliJ, l'ordre de démarrage et les scénarios Postman `401`/`403`/autorisés sont détaillés dans [Documentation/10-keycloak-security.md](Documentation/10-keycloak-security.md).

## 6.4 D?ploiement Docker Compose

Les images Docker des applications, le frontend Angular, les volumes persistants, les deux instances Eureka et le sc?nario de load balancing sont d?crits dans [Documentation/11-docker-deployment.md](Documentation/11-docker-deployment.md). Le navigateur ouvre `http://localhost:4200`; le frontend relaie les API m?tier exclusivement au Gateway.

---

## 7. Instructions pour lancer le projet

### 7.1 Prérequis
- **JDK 17 ou 21** (`ms-21.0.8`)
- **MySQL (XAMPP ou WAMP)** : démarrer MySQL depuis le panneau de contrôle XAMPP.
- **Maven Wrapper** : `./mvnw` inclus dans chaque projet.

### 7.2 Démarrer les 2 instances Eureka
```bash
# Terminal 1 - Eureka Instance 1
cd Backend/eureka-server
./mvnw spring-boot:run

# Terminal 2 - Eureka Instance 2
cd Backend/eureka-server
./mvnw spring-boot:run -Dspring-boot.run.profiles=eureka2
```

### 7.3 Démarrer les 2 instances de `drug-catalog-service`
```bash
# Terminal 3 - Instance 1 (port 8082)
cd Backend/drug-catalog-service
./mvnw spring-boot:run

# Terminal 4 - Instance 2 (port 8092)
cd Backend/drug-catalog-service
SERVER_PORT=8092 ./mvnw spring-boot:run
```

---

## 8. Organisation & Planning

| Séance | Étape | Statut |
|---|---|---|
| S4 | Validation de la conception | ✅ Validé |
| **S5** | **Eureka (HA) + CRUD + Actuator** | **✅ Fonctionnel & Validé** |
| S6 | Communication synchrone (OpenFeign + Resilience4j) | ✅ Implémentée pour les workflows documentés |
| S7 | Communication asynchrone (RabbitMQ) | ✅ Outbox, événements catalogue et consommateur Notification implémentés |
| S8 | Sécurité Keycloak (JWT) | ✅ Realm, resource servers, rôles et propagation de token implémentés |
| S9 | Dockerisation | Images multi-stage, Compose complet et frontend Gateway pr?par?s; validation du d?marrage ? terminer |
| S10 | Soutenance finale | À venir |
