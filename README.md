# Pharmap

> Trouvez et réservez vos médicaments dans les pharmacies proches de vous

Projet du module **AWD (Applications Web Distribuées)** : application web en **architecture microservices** (Spring Boot, Spring Cloud, Keycloak, Docker). Année universitaire 2026-2027.

## 1. Le sujet

En Tunisie, les pénuries de médicaments obligent les patients à faire le tour des pharmacies. Pharmap leur permet de **trouver** un médicament en stock près de chez eux, de le **réserver**, de déposer leur **ordonnance** et d'être **alertés** d'un retour en stock. Les pharmaciens publient leur stock et traitent réservations et ordonnances.

Acteurs : **Patient**, **Pharmacien**, **Administrateur**. Détails : [Documentation/01-sujet-acteurs-fonctionnalites.md](Documentation/01-sujet-acteurs-fonctionnalites.md)

## 2. L'équipe

| Membre | Microservice | Base |
|---|---|---|
| Manel Ouni | `pharmacy-service` | MySQL |
| Youssef Bahdoudi | `drug-catalog-service` | MySQL |
| Mohamed Rayen Souayah | `stock-service` | MySQL |
| Mohamed Dhia Rached | `prescription-service` | MySQL |
| Mehdi Ben Moussa | `reservation-service` | MySQL |
| Groupe | `notification-service` (commun) | MongoDB |

## 3. Architecture

![Architecture](Documentation/Diagrams/architecture.svg)

| Composant | Technologie | Port |
|---|---|---|
| API Gateway | Spring Cloud Gateway | 8080 |
| Eureka | Spring Cloud Netflix Eureka | 8761 |
| Config Server | Spring Cloud Config | 8888 |
| Keycloak | Keycloak 26 | 8180 |
| RabbitMQ | RabbitMQ 3.13 | 5672 / 15672 |
| pharmacy-service | Spring Boot · MySQL | 8081 |
| drug-catalog-service | Spring Boot · MySQL | 8082 |
| stock-service | Spring Boot · MySQL | 8083 |
| prescription-service | Spring Boot · MySQL | 8084 |
| reservation-service | Spring Boot · MySQL | 8085 |
| notification-service | Spring Boot · MongoDB | 8086 |

- Communication **synchrone** : OpenFeign + Resilience4j (circuit breaker, fallback).
- Communication **asynchrone** : RabbitMQ (exchange `pharmap.events`).

## Captures Eureka

Les deux tableaux confirment la réplication des deux nœuds Eureka et des deux instances Stock Service (`8083` et `8087`).

### Eureka sur le port 8761

![Dashboard Eureka 8761](Documentation/Captures/eureka-8761.png)

### Eureka sur le port 8762

![Dashboard Eureka 8762](Documentation/Captures/eureka-8762.png)

## Captures Actuator

### Santé du service

![Actuator health](Documentation/Captures/actuator-health.png)

### Informations du service

![Actuator info](Documentation/Captures/actuator-info.png)

### Métriques disponibles

![Actuator metrics](Documentation/Captures/actuator-metrics.png)

### Requêtes HTTP

![Actuator requêtes HTTP](Documentation/Captures/actuator-http-requests.png)

## Atelier RabbitMQ et homework Stock

`job-service` publie `Nouvelle offre disponible : <nom>` vers la file durable `jobQueue`;
`candidat-service` consomme la notification et l'écrit dans ses logs. Les captures montrent
un message conservé quand le consommateur est arrêté, puis consommé après son redémarrage.

### File `jobQueue` en attente du consommateur

![RabbitMQ jobQueue avec un message prêt](Documentation/Captures/rabbitmq-jobqueue-ready.png)

### Création de l'offre (HTTP 201)

![Création d'une offre depuis Swagger](Documentation/Captures/rabbitmq-job-created.png)

### File après redémarrage du consommateur

![RabbitMQ jobQueue après consommation](Documentation/Captures/rabbitmq-jobqueue-consumed.png)

Le homework de **Mohamed Rayen Souayah — Stock Service** comprend quatre parcours synchrones
(recherche par médicament, inventaire pharmacie, mise à jour contrôlée par deux services,
vérification d'une quantité d'achat par deux services) et trois événements asynchrones
(`stock.replenished`, `stock.low`, `stock.out`). Les contrats et scénarios sont détaillés dans
[`Backend/stock-service/README.md`](Backend/stock-service/README.md).

## 4. Structure du dépôt

```
Backend/            un projet Maven par microservice + eureka-server, config-server, api-gateway
Frontend/           application Angular
Documentation/
  Presentation/     support de présentation
  Diagrams/         architecture, cas d'utilisation, données, séquences (Mermaid + SVG)
  Captures/         captures des dashboards Eureka
  0X-*.md           dossier de conception
docker-compose.yml  bases de données, RabbitMQ, Keycloak
```

## 5. Documentation de conception

| | |
|---|---|
| [Checklist séance 4](Documentation/00-checklist-seance4.md) | où trouver chaque élément |
| [1. Sujet, acteurs, fonctionnalités](Documentation/01-sujet-acteurs-fonctionnalites.md) | |
| [2. Découpage en microservices](Documentation/02-decoupage-microservices.md) | |
| [3. Données par service](Documentation/03-donnees.md) | |
| [4. Interactions](Documentation/04-interactions.md) | synchrone / asynchrone |
| [5. API REST](Documentation/05-api-rest.md) | endpoints |
| [6. Architecture technique](Documentation/06-architecture.md) | stack, sécurité, ports |
| [7. Organisation, planning, risques](Documentation/07-organisation-planning-risques.md) | |
| [8. Partie individuelle](Documentation/08-conception-individuelle.md) | diagramme de classes, interactions, contrat d'API de chaque service |
| [Script oral (1 min / étudiant)](Documentation/Presentation/Script_Oral_1min.md) | |

## 6. Lancer le projet en local

**Prérequis** : JDK 17, Maven 3.9+ (ou les `mvnw` fournis), Docker Desktop, Node.js (pour le front).

```bash
# 1. Infrastructure : choisir ce dont on a besoin...
docker compose up -d mysql-pharmacy rabbitmq     # exemple pour pharmacy-service
# ... ou tout démarrer
docker compose up -d

# 2. Infrastructure Spring Cloud (dans cet ordre, depuis l'IDE ou en ligne de commande)
cd Backend/eureka-server && ./mvnw spring-boot:run     # http://localhost:8761
cd Backend/config-server && ./mvnw spring-boot:run     # http://localhost:8888
cd Backend/api-gateway   && ./mvnw spring-boot:run     # http://localhost:8080

# 3. Un microservice (exemple)
cd Backend/pharmacy-service && ./mvnw spring-boot:run # Swagger : http://localhost:8081/swagger-ui.html
```

Chaque microservice démarre **seul** : Eureka et le Config Server sont optionnels en développement. Les services dépendant d'autres services sont testés avec des *stubs* (voir [CONTRIBUTING.md](CONTRIBUTING.md)). Les tests (`./mvnw test`) n'ont besoin d'aucune infrastructure (H2 en mémoire).

**Port déjà utilisé ?** Chaque service lit son port dans la variable `SERVER_PORT` (ex. Oracle XE occupe souvent le 8080) : `SERVER_PORT=8088 ./mvnw spring-boot:run`. Mettre à jour le port du front en conséquence.

La dockerisation complète (un seul `docker compose up` pour tout) est prévue en séance 9.

## 7. Organisation

Gestion de projet : **GitHub Projects** (Kanban). Workflow Git et conventions : [CONTRIBUTING.md](CONTRIBUTING.md). Planning et risques : [Documentation/07-organisation-planning-risques.md](Documentation/07-organisation-planning-risques.md).

| Séance | Étape |
|---|---|
| S4 | Validation de la conception *(étape actuelle)* |
| S5 | CRUD + API Gateway |
| S6 | Communication synchrone |
| S7 | Communication asynchrone |
| S8 | Sécurité Keycloak |
| S9 | Dockerisation |
| S10 | Soutenance |
