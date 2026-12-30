# 8. Dockerisation : `pharmacy-service`

Périmètre actuel : `pharmacy-service` (MS1), l'infrastructure dont il a besoin et les écrans Pharmacies du front.
Les autres microservices ne sont pas encore dockerisés ; seules leurs bases figurent dans `docker-compose.yml`.

## Démarrer

Prérequis : Docker Desktop lancé. Ni JDK ni Maven ni Node : tout est compilé dans les images.

```powershell
docker compose up -d --build frontend
```

Demander `frontend` suffit : Compose démarre toutes ses dépendances, dans l'ordre, et rien d'autre.

| Adresse | Rôle |
|---|---|
| http://localhost:4200 | Front Angular |
| http://localhost:8085/api/pharmacies | API, par la Gateway |
| http://localhost:8763 et http://localhost:8764 | Les deux nœuds Eureka |
| http://localhost:8180 | Keycloak (admin / admin), voir [9. Sécurité](09-securite-keycloak.md) |
| http://localhost:15672 | Console RabbitMQ (guest / guest), port réglable : voir ci-dessous |

Si un RabbitMQ est déjà installé sur Windows, c'est lui qui répond sur `localhost:15672`. Mettre alors `RABBITMQ_CONSOLE_PORT=15673`
dans `.env`, relancer la commande et ouvrir http://localhost:15673. Les conteneurs, eux, utilisent toujours le RabbitMQ du compose.

## Ce que contient le compose

| Exigence de l'atelier | Réalisation |
|---|---|
| Un Dockerfile par service | `Backend/{pharmacy-service,eureka-server,config-server,api-gateway}` et `Frontend/pharmap-web` : compilation puis image d'exécution légère |
| Une base par microservice | `mysql-pharmacy`, utilisée par `pharmacy-service` seul |
| Réseau commun | `pharmap_default`, créé par Compose ; les conteneurs se joignent par nom de service |
| Un volume par image | `mysql-pharmacy-data`, `rabbitmq-data` pour les données ; `pharmacy-logs`, `eureka-logs`, `config-logs`, `gateway-logs`, `frontend-logs` pour les journaux |
| Ordre de lancement | `depends_on` avec `condition: service_healthy` : chaque étape attend que la précédente réponde vraiment |
| Sécurité | `keycloak`, dont dépendent `pharmacy-service` et la Gateway |
| Accès par la Gateway | `pharmacy-service` ne publie aucun port ; nginx transmet `/api` à la Gateway |
| Communication asynchrone | Ajouter ou retirer une garde publie `pharmacy.duty.changed` sur l'exchange `pharmap.events` |
| Plusieurs instances | 2 Eureka répliqués, 2 `pharmacy-service` |

Ordre obtenu :

```
mysql-pharmacy, rabbitmq, keycloak, eureka-server-1
  -> eureka-server-2 -> config-server
    -> pharmacy-service-1 (crée le schéma et les données) -> pharmacy-service-2
      -> api-gateway -> frontend
```

La communication synchrone (OpenFeign) n'est pas démontrable avec ce seul service : MS1 est un service source, il est appelé
par stock, prescription et reservation mais n'appelle personne (voir [4. Interactions](04-interactions.md)).

## Vérifier pendant la validation

**Load balancing (round robin).** Page « Répartition de charge » du front, ou :

```powershell
1..10 | ForEach-Object { (Invoke-WebRequest http://localhost:8085/api/pharmacies -UseBasicParsing).Headers["X-Served-By"] }
```

L'en-tête `X-Served-By` est ajouté par `pharmacy-service` et donne le nom de l'instance qui a répondu.

**Panne d'une instance.** Les lectures continuent sur l'autre : si la Gateway tombe sur l'instance arrêtée, elle réessaie
(une seconde d'attente au plus par essai). Les écritures ne sont pas rejouées, pour ne rien créer en double :

```powershell
docker stop pharmap-pharmacy-service-1
```

```powershell
docker start pharmap-pharmacy-service-1
```

**Panne d'un Eureka.** `docker stop pharmap-eureka-server-1` : l'autre nœud garde le registre et l'application répond toujours.

**Persistance.** `docker compose down` puis `docker compose up -d frontend` : les pharmacies sont conservées.
`docker compose down -v` efface aussi les volumes, donc **toutes** les bases du projet.

## Publier sur Docker Hub

1. Copier `.env.example` en `.env` et y mettre son identifiant Docker Hub dans `DOCKERHUB_USER`.
2. Se connecter :

```powershell
docker login
```

3. Reconstruire les images sous ce nom, puis les publier (chaque dépôt est créé au premier envoi) :

```powershell
docker compose build eureka-server-1 config-server pharmacy-service-1 api-gateway frontend
```

```powershell
docker compose push eureka-server-1 config-server pharmacy-service-1 api-gateway frontend
```

Sur une autre machine (KillerCoda par exemple), `docker compose pull frontend --include-deps` puis
`docker compose up -d --no-build frontend` utilisent les images publiées, avec le même `.env`.

## Ajouter un autre microservice

Copier le Dockerfile de `pharmacy-service` en changeant `EXPOSE`, reprendre le bloc `x-pharmacy` du compose avec sa base,
puis ajouter le service au `depends_on` de `api-gateway`.
