# 8. Dockerisation

Un seul fichier, `docker-compose.yml`, lance toute l'application : 20 conteneurs. Les services des coéquipiers sont construits
depuis les dossiers de `Backend/` ([equipe/README.md](../equipe/README.md)).

## Démarrer

Prérequis : Docker Desktop lancé, environ 6 Go de mémoire pour Docker. Ni JDK ni Maven ni Node : tout est compilé dans les images.

```powershell
docker compose up -d --build            # toute l'application
docker compose up -d --build frontend   # seulement pharmacy-service et ce dont il dépend
```

La première construction est longue ; ensuite `docker compose up -d` suffit. Arrêter les applications lancées depuis l'IDE
avant : elles occupent les ports 8085, 8763 et 8888. Pour vérifier l'ensemble : `docker compose --profile verification run --rm verification`.

| Adresse | Rôle |
|---|---|
| http://localhost:4200 | Front Angular |
| http://localhost:8085/api/pharmacies | API, par la Gateway |
| http://localhost:8085/swagger-ui.html | Swagger des six microservices, par la Gateway |
| http://localhost:8763 et http://localhost:8764 | Les deux nœuds Eureka |
| http://localhost:8180 | Keycloak (admin / admin), voir [9. Sécurité](09-securite-keycloak.md) |
| http://localhost:15673 | Console RabbitMQ (guest / guest), port réglable : voir ci-dessous |

Si un RabbitMQ est déjà installé sur Windows, c'est lui qui répond sur `localhost:15672`. Mettre alors `RABBITMQ_CONSOLE_PORT=15673`
dans `.env`, relancer la commande et ouvrir http://localhost:15673. Les conteneurs, eux, utilisent toujours le RabbitMQ du compose.

## Ce que contient le compose

| Exigence de l'atelier | Réalisation |
|---|---|
| Un Dockerfile par service | `Backend/{pharmacy-service,notification-service,eureka-server,config-server,api-gateway}` et `Frontend/pharmap-web` : compilation puis image d'exécution légère |
| Une base par microservice | Cinq MySQL et un MongoDB, chacun utilisé par un seul service |
| Réseau commun | `pharmap_default`, créé par Compose ; les conteneurs se joignent par nom de service |
| Un volume par image | `mysql-pharmacy-data`, `rabbitmq-data` pour les données ; `pharmacy-logs`, `eureka-logs`, `config-logs`, `gateway-logs`, `frontend-logs` pour les journaux |
| Ordre de lancement | `depends_on` avec `condition: service_healthy` : chaque étape attend que la précédente réponde vraiment |
| Sécurité | `keycloak`, dont dépendent `pharmacy-service` et la Gateway |
| Accès par la Gateway | Aucun microservice métier ne publie de port ; nginx transmet `/api` à la Gateway |
| Communication synchrone | `stock-service` appelle `pharmacy-service` et `drug-catalog-service` par OpenFeign ; `reservation-service` en appelle quatre, `notification-service` deux |
| Communication asynchrone | Ajouter ou retirer une garde publie `pharmacy.duty.changed` sur l'exchange `pharmap.events` ; `DutyAuditListener` et `notification-service` le consomment |
| Plusieurs instances | 2 Eureka répliqués, 2 `pharmacy-service` |

Ordre obtenu :

```
mysql-pharmacy, rabbitmq, keycloak, eureka-server-1
  -> eureka-server-2 -> config-server
    -> pharmacy-service-1 (crée le schéma et les données)
    -> stock-service-1 (crée les tables) -> stock-service-2
      -> api-gateway -> frontend
les autres microservices, chacun après sa base, RabbitMQ, Keycloak et le Config Server
```

MS1 est un service source : il est appelé par stock, prescription et reservation mais n'appelle personne
(voir [4. Interactions](04-interactions.md)). La communication synchrone se montre donc avec un service appelant.

## Communication synchrone avec les services de l'équipe

Toute l'application doit être lancée.

Avec `Get-Token` ([9. Sécurité](09-securite-keycloak.md)), créer un médicament, une seule fois (409 s'il existe déjà) :

```powershell
$h = @{ Authorization = "Bearer $(Get-Token admin)" }
Invoke-RestMethod http://localhost:8085/api/drugs -Method Post -Headers $h -ContentType "application/json" -Body '{"brandName":"Doliprane","dci":"Paracetamol","form":"Comprime","dosage":"500 mg","laboratory":"Sanofi","requiresPrescription":false,"price":4.5}'
```

Puis fixer son stock et demander sa disponibilité, autant de fois que voulu :

```powershell
$h = @{ Authorization = "Bearer $(Get-Token admin)" }
$drug = (Invoke-RestMethod http://localhost:8085/api/drugs) | Where-Object brandName -eq "Doliprane" | Select-Object -First 1
Invoke-RestMethod "http://localhost:8085/api/stocks/1/$($drug.id)" -Method Put -Headers $h -ContentType "application/json" -Body '{"quantity":20}'
Invoke-RestMethod http://localhost:8085/api/stocks/check-availability -Method Post -Headers $h -ContentType "application/json" -Body "{""pharmacyId"":1,""drugId"":$($drug.id),""quantity"":2}"
```

| Cas | Réponse de `stock-service` |
|---|---|
| Pharmacie et médicament existants | 200 |
| `pharmacyId` 999 | 404 : `pharmacy-service` ne la connaît pas |
| `docker stop pharmap-pharmacy-service-1 pharmap-pharmacy-service-2` | 503 : circuit breaker |

## Vérifier pendant la validation

**Load balancing (round robin).** Page « Répartition de charge » du front, ou :

```powershell
1..10 | ForEach-Object { (Invoke-WebRequest http://localhost:8085/api/pharmacies -UseBasicParsing).Headers["X-Served-By"] }
```

L'en-tête `X-Served-By` est ajouté par `pharmacy-service` et donne le nom de l'instance qui a répondu.

**Load balancing (random).** Mettre `LB_STRATEGY=random` dans `.env`, puis `docker compose up -d --no-build api-gateway` : la même
commande donne une suite irrégulière. Remettre `round-robin` ensuite.

**Communication asynchrone.** Ajouter une garde depuis le front, puis lire la trace du consommateur (chaque événement est traité par une
seule des deux instances) :

```powershell
docker compose logs pharmacy-service-1 pharmacy-service-2 | Select-String "AUDIT duty"
```

**Panne d'une instance.** Les lectures continuent sur l'autre : si la Gateway tombe sur l'instance arrêtée, elle réessaie
(une seconde d'attente au plus par essai). Les écritures ne sont pas rejouées, pour ne rien créer en double :

```powershell
docker stop pharmap-pharmacy-service-1
```

```powershell
docker start pharmap-pharmacy-service-1
```

**Panne d'un Eureka.** `docker stop pharmap-eureka-server-1` : l'autre nœud garde le registre et l'application répond toujours.
Eureka ne s'inscrit pas dans son propre annuaire (`register-with-eureka: false`) : la page ne montre que ses clients.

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
docker compose build eureka-server-1 config-server pharmacy-service-1 notification-service api-gateway frontend
```

```powershell
docker compose push eureka-server-1 config-server pharmacy-service-1 notification-service api-gateway frontend
```

## Tester sur GitHub Codespaces

Toute l'application démarre dans une machine GitHub, sans rien installer sur le PC.

1. Sur GitHub, choisir la branche, puis *Code > Codespaces > ... > New with options*, machine **4-core / 16 Go**.
2. Attendre la fin du terminal de création : `.devcontainer/demarrer.sh` construit les images et démarre les conteneurs. Le premier lancement est le plus long.
3. Onglet **Ports** : ouvrir 4200 (front) ou 8085 (ajouter `/swagger-ui.html`), 8763 (Eureka), 15673 (RabbitMQ).
4. Vérifier toute l'application : `docker compose --profile verification run --rm verification`, qui doit finir par « Tout est conforme. »

Le script écrit dans `.env` les adresses publiques du Codespace avant le premier démarrage, car Keycloak les mémorise.
Le navigateur joint Keycloak par le nginx du front (`/realms/pharmap`), donc à la même adresse : les ports restent privés et aucun réglage CORS n'est nécessaire.

Arrêter le Codespace après la démonstration (*Codespaces > ... > Stop codespace*) : il consomme le quota gratuit tant qu'il tourne.

## Ajouter un autre microservice

Copier le Dockerfile de `pharmacy-service` en changeant `EXPOSE`, reprendre le bloc `x-pharmacy` du compose avec sa base,
puis ajouter le service au `depends_on` de `api-gateway`.

## Deux instances de stock-service

`stock-service-1` et `stock-service-2` partagent la base `mysql-stock` et sont inscrites sous le même nom dans Eureka. La Gateway répartit les appels entre elles ; l'en-tête `X-Stock-Instance` indique celle qui a répondu.

| Essai | Résultat attendu |
|---|---|
| Front, « Répartition de charge », service `stock-service` | les deux instances répondent |
| `docker stop pharmap-stock-service-2`, puis le même essai | seule `stock-service:8083` répond |
| `docker start pharmap-stock-service-2` | la seconde instance revient en quelques secondes |

Pour limiter la mémoire, la seconde instance de `pharmacy-service` est facultative : `docker compose --profile pharmacy-ha up -d`.
Monitoring : [monitoring/README.md](../monitoring/README.md).
