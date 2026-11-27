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

Documentation OpenAPI et Swagger UI accessible sur `http://localhost:8082/swagger-ui.html` :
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
| S6 | Communication synchrone (OpenFeign + Resilience4j) | À venir |
| S7 | Communication asynchrone (RabbitMQ) | À venir |
| S8 | Sécurité Keycloak (JWT) | À venir |
| S9 | Dockerisation | À venir |
| S10 | Soutenance finale | À venir |
