# 8. Dockerisation : `pharmacy-service`

Périmètre actuel : `pharmacy-service` (MS1), l'infrastructure dont il a besoin et les écrans Pharmacies du front.
`docker-compose.equipe.yml` y ajoute `stock-service` et `drug-catalog-service`, construits depuis les branches de l'équipe, pour montrer
la communication synchrone. `prescription-service`, `reservation-service` et `notification-service` ne sont pas encore dockerisés.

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
| Communication synchrone | `stock-service` appelle `pharmacy-service` et `drug-catalog-service` par OpenFeign (`docker-compose.equipe.yml`) |
| Communication asynchrone | Ajouter ou retirer une garde publie `pharmacy.duty.changed` sur l'exchange `pharmap.events` ; `DutyAuditListener` le consomme |
| Plusieurs instances | 2 Eureka répliqués, 2 `pharmacy-service` |

Ordre obtenu :

```
mysql-pharmacy, rabbitmq, keycloak, eureka-server-1
  -> eureka-server-2 -> config-server
    -> pharmacy-service-1 (crée le schéma et les données) -> pharmacy-service-2
      -> api-gateway -> frontend
```

MS1 est un service source : il est appelé par stock, prescription et reservation mais n'appelle personne
(voir [4. Interactions](04-interactions.md)). La communication synchrone se montre donc avec un service appelant.

## Communication synchrone avec les services de l'équipe

```powershell
docker compose -f docker-compose.yml -f docker-compose.equipe.yml up -d --build frontend stock-service
```

Le code de l'équipe est lu sur GitHub à un commit fixé dans le fichier ; rien n'est copié ni modifié ici. Pour prendre une
version plus récente, changer l'identifiant du commit.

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
docker compose build eureka-server-1 config-server pharmacy-service-1 api-gateway frontend
```

```powershell
docker compose push eureka-server-1 config-server pharmacy-service-1 api-gateway frontend
```

## Tester sur KillerCoda

Dans *Playgrounds > Ubuntu*, tester d'abord une image seule, comme dans l'énoncé :

```bash
docker pull manel799/pharmap-eureka-server:1.2.2
docker run -d --name eureka -p 8761:8761 -e SERVER_PORT=8761 manel799/pharmap-eureka-server:1.2.2
```

Puis l'application complète, qui demande environ 4 Go de mémoire :

```bash
git clone -b pharmacy-service-manel-ouni https://github.com/Josef-Bah/Pharmap-4SSA16-G1.git && cd Pharmap-4SSA16-G1
cp .env.example .env
```

Dans `.env`, mettre `DOCKERHUB_USER=manel799`, puis dans `PUBLIC_FRONT_URL` et `PUBLIC_KEYCLOAK_URL` les adresses que
KillerCoda donne aux ports 4200 et 8180 (*Traffic / Ports*), sans `/` final. Elles doivent être en place avant le premier démarrage :

```bash
docker compose pull frontend --include-deps && docker compose up -d --no-build frontend
```

## Ajouter un autre microservice

Copier le Dockerfile de `pharmacy-service` en changeant `EXPOSE`, reprendre le bloc `x-pharmacy` du compose avec sa base,
puis ajouter le service au `depends_on` de `api-gateway`.
