# Docker Compose — déploiement Pharmap

## Ce qui est conteneurisé

`docker-compose.yml` construit les images des neuf applications Spring Boot et du frontend Angular. Il lance une base MySQL par service JPA, MongoDB pour les notifications, RabbitMQ, Keycloak, deux registres Eureka, le Config Server, l’API Gateway et le frontend. Tous les conteneurs partagent le réseau `pharmap-net`; les bases, le broker, Keycloak et les applications ont des volumes nommés. Les conteneurs applicatifs ne publient pas leurs ports métier sur l’hôte: le navigateur utilise le frontend, qui relaie `/api/**` au Gateway.

Les dépendances Compose attendent l’état `healthy` des bases, du broker, de Keycloak, d’Eureka et du Config Server avant de démarrer les services qui en ont besoin. Le Gateway attend à son tour les microservices. Les applications Spring tournent sur Java 17, avec un utilisateur non root dans chaque image.

## Installer Docker Desktop sur Windows

Installer Docker Desktop avec le backend WSL 2, le démarrer, puis vérifier dans PowerShell:

```powershell
wsl --status
docker version
docker compose version
```

Les prérequis Windows et WSL 2 sont décrits dans la [documentation officielle Docker Desktop pour Windows](https://docs.docker.com/desktop/setup/install/windows-install/). Si l’installateur demande un redémarrage, terminer celui-ci puis ouvrir Docker Desktop avant de continuer.

## Préparer les variables locales

Copier `.env.example` en `.env`, remplacer `DOCKERHUB_USERNAME` par le nom de votre compte Docker Hub, puis générer une clé privée d’outbox de 32 octets:

```powershell
$bytes = [byte[]]::new(32)
[Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[Convert]::ToBase64String($bytes)
```

Mettre la valeur produite dans `PHARMAP_TOKEN_ENCRYPTION_KEY` dans `.env`. Le fichier `.env` est ignoré par Git. Ne pas réutiliser la clé d’un autre environnement.

## Construire et démarrer

Depuis la racine du dépôt:

```powershell
docker compose config
docker compose up --build -d
docker compose ps
```

L’interface est sur `http://localhost:4200`; Eureka est sur `http://localhost:8761` et `http://localhost:8762`; Keycloak est sur `http://localhost:8180/admin/`; Swagger centralisé est sur `http://localhost:8088/swagger-ui.html`. Dans l’interface, se connecter avec l’un des comptes Pharmap du realm importé. Les requêtes métier passent par `/api/**` sur le frontend et Nginx les relaie uniquement à `api-gateway:8080`.

Pour suivre le démarrage et les erreurs:

```powershell
docker compose ps
docker compose logs -f eureka-1 eureka-2 config-server api-gateway
docker compose logs -f drug-catalog-service notification-service
```

## Vérifier le load balancing

Le catalogue utilise déjà `RandomLoadBalancer`. Ajouter une deuxième instance sans publier son port sur l’hôte:

```powershell
docker compose up --build -d --scale drug-catalog-service=2
```

Après l’enregistrement des deux instances, ouvrir Eureka et vérifier qu’elles apparaissent toutes les deux sous `DRUG-CATALOG-SERVICE`. Le Gateway route `/api/drugs/instance` vers le service catalog; la réponse inclut le nom de conteneur afin de rendre l’instance choisie visible. Répéter quelques requêtes authentifiées:

```powershell
$token = (Invoke-RestMethod -Method Post `
  -Uri 'http://localhost:8180/realms/pharmap/protocol/openid-connect/token' `
  -ContentType 'application/x-www-form-urlencoded' `
  -Body 'client_id=pharmap-client&grant_type=password&username=pharmap-user&password=PharmapUser123%21&scope=openid').access_token

1..10 | ForEach-Object {
  Invoke-RestMethod -Uri 'http://localhost:8088/api/drugs/instance' `
    -Headers @{ Authorization = "Bearer $token" } | Select-Object -ExpandProperty instance
}
```

Le choix est aléatoire; une courte série peut sélectionner plusieurs fois le même conteneur. Les logs du Gateway et de Eureka permettent de confirmer la présence des deux instances. Pour tester plusieurs instances Pharmacy, Compose peut aussi être lancé avec `--scale pharmacy-service=2`; la stratégie déjà configurée choisit la priorité la plus basse, et non le round robin.

## Construire et publier sur Docker Hub

Après authentification avec `docker login`, `.env` doit contenir le namespace Docker Hub. Construire les images:

```powershell
docker compose build
```

Publier les images applicatives (pas les images publiques MySQL, MongoDB, RabbitMQ ou Keycloak):

```powershell
docker compose push eureka-1 eureka-2 config-server api-gateway pharmacy-service drug-catalog-service stock-service prescription-service reservation-service notification-service frontend
```

Compose tague chaque image sous `DOCKERHUB_USERNAME/pharmap-...:IMAGE_TAG`. Les identifiants Docker Hub ne sont pas stockés dans le dépôt.

## Arrêter l’application

```powershell
docker compose down
```

Les volumes persistent. Pour les supprimer avec les données locales, lancer `docker compose down --volumes`.
