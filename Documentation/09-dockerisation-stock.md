# 9. Conteneurisation de stock-service (Homework S8)

Responsable : **Mohamed Rayen Souayah**. Fichier principal : [`docker-compose.stock.yml`](../docker-compose.stock.yml).

## Consigne et réponse

| Consigne | Réponse |
|---|---|
| Un Dockerfile par microservice | `Backend/stock-service/Dockerfile`, et ceux de `eureka-server`, `config-server`, `api-gateway` |
| Une base de données par microservice | `mysql-stock`, `mysql-pharmacy`, `mysql-drugcatalog` (image `mysql:8.4`) |
| Même réseau | `pharmap-net` |
| Un volume par conteneur | données MySQL et RabbitMQ, journaux des services et de nginx |
| Ordre de lancement | `depends_on` avec `condition: service_healthy` |
| Communication synchrone | stock-service appelle pharmacy-service et drug-catalog-service (OpenFeign, adresses fournies par Eureka) |
| Communication asynchrone | stock-service publie `stock.*` et consomme `reservation.*` (RabbitMQ) |
| Front uniquement via la Gateway | nginx transmet `/api` à `api-gateway:8080`, et à rien d'autre |
| Plusieurs instances et load balancing | 2 Eureka répliqués, 2 `stock-service`, stratégie Random dans la Gateway |

`pharmacy-service` et `drug-catalog-service` appartiennent à d'autres membres. Ils sont lancés car stock-service en dépend, avec un CRUD minimal suffisant pour cette démonstration. Aucun Dockerfile n'est ajouté dans leurs dossiers : il est écrit dans le compose (`dockerfile_inline`). Leurs versions complètes sont dans leurs propres branches.

## Architecture

```mermaid
flowchart LR
  N[Navigateur] --> F[front nginx :4200]
  F -->|/api| G[api-gateway :18080]
  G -->|Random| S1[stock-service-1 :8083]
  G -->|Random| S2[stock-service-2 :8087]
  G --> P[pharmacy-service]
  G --> D[drug-catalog-service]
  S1 & S2 -->|OpenFeign| P & D
  S1 & S2 --> DB[(mysql-stock)]
  S1 & S2 <-->|événements| R[[RabbitMQ]]
  P --> DP[(mysql-pharmacy)]
  D --> DD[(mysql-drugcatalog)]
  G & S1 & S2 -.->|clés publiques| K[keycloak :8180]
  E1[eureka-server-1 :8761] <-->|réplication| E2[eureka-server-2 :8762]
```

Tous les services s'enregistrent auprès des deux Eureka et lisent leur configuration sur `config-server`.

## Lancer

Prérequis : Docker Desktop démarré. Arrêter d'abord les services lancés depuis IntelliJ, car ils utilisent les mêmes ports.

```powershell
docker compose -f docker-compose.stock.yml up -d --build    # premier lancement : téléchargements longs
docker compose -f docker-compose.stock.yml ps               # tout doit être "healthy"
docker compose -f docker-compose.stock.yml logs -f stock-service-1
docker compose -f docker-compose.stock.yml down             # arrêt, les données restent dans les volumes
```

Dans IntelliJ : configuration **Stock - Docker Compose**, bouton Run.

| Adresse | Contenu |
|---|---|
| http://localhost:4200 | Front |
| http://localhost:18080/swagger-ui.html | API Gateway (Swagger) |
| http://localhost:8761 et http://localhost:8762 | Eureka |
| http://localhost:8180 | Keycloak (admin / admin) |
| http://localhost:15673 | RabbitMQ (guest / guest) |

Port déjà utilisé : créer un fichier `.env` à la racine, par exemple `GATEWAY_PORT=18081`. Variables disponibles : `FRONT_PORT`, `GATEWAY_PORT`, `EUREKA1_PORT`, `EUREKA2_PORT`, `STOCK1_PORT`, `STOCK2_PORT`, `MYSQL_STOCK_PORT`, `RABBITMQ_UI_PORT`.

## Publier sur Docker Hub

Compte : [rayensouayah07](https://hub.docker.com/u/rayensouayah07). Pour un autre compte, définir `DOCKERHUB_USER` dans `.env`.

```powershell
docker login
docker compose -f docker-compose.stock.yml build
docker compose -f docker-compose.stock.yml push stock-service-1 eureka-server-1 config-server api-gateway front
```

Le nom d'image `rayensouayah07/<image>:1.1` (`1.0` : version S8, `1.1` : avec la sécurité S9) remplace le `docker tag` de l'atelier. Les images des deux autres membres ne sont pas publiées.

## Scénario de validation

Depuis le Homework S9, les actions protégées demandent un compte Keycloak : voir [10. Sécurité](10-securite-keycloak-stock.md).

1. **Données** : front, se connecter en `admin` / `admin`, page « Pharmacies et médicaments », bouton « Charger des données de démonstration ».
2. **Synchrone** : `PUT http://localhost:18080/api/stocks/999/1` avec `{"quantity": 5}` et le jeton de `admin` renvoie 404 « Pharmacie 999 introuvable ». stock-service a interrogé pharmacy-service.
3. **Panne** : `docker stop pharmacy-service`, puis modifier un stock : réponse 503, rien n'est enregistré. Relancer avec `docker start pharmacy-service`.
4. **Asynchrone** : bloquer 2 unités dans « Réservations » et noter le numéro. Publier `reservation.cancelled` avec un jeton (fonction `Send-Cancel` du document 10). Les unités sont libérées dans « Stock ».
5. **Load balancing** : page « Load balancing », 40 requêtes : les deux instances répondent. L'en-tête `X-Stock-Instance` donne l'instance.
6. **Tolérance aux pannes** : `docker stop stock-service-2`, recommencer : tout passe par l'instance 8083.
7. **Volumes** : `down` puis `up -d` : les données sont toujours là.

## Questions probables

- **Pourquoi deux étapes dans le Dockerfile ?** La première compile avec Maven, la seconde ne garde que Java et le `.jar`. L'image est plus petite et correspond toujours au code actuel. Avec `ADD target/*.jar`, un ancien `.jar` pourrait être embarqué.
- **Pourquoi `service_healthy` et pas seulement `depends_on` ?** `depends_on` seul attend le démarrage du conteneur, pas que MySQL ou Eureka soit prêt à répondre.
- **Pourquoi `mysql-stock:3306` et non `localhost:3309` ?** Dans le réseau Docker, chaque conteneur est joint par son nom et son port interne. 3309 n'existe que côté Windows.
- **Random ou Round Robin ?** La Gateway utilise Random pour stock-service (`StockRandomLoadBalancerConfiguration`), Least Active pour pharmacy-service et Round Robin, la stratégie par défaut, pour les autres.
- **Pourquoi les tâches planifiées seulement sur l'instance 1 ?** Avec deux relais, un même événement de l'outbox pourrait être publié deux fois. Si l'instance 1 s'arrête, les événements restent en base et partent à son retour.
- **Pourquoi Eureka n'apparaît pas dans sa propre liste ?** C'est l'annuaire, pas un service à découvrir : `register-with-eureka` et `fetch-registry` valent `false`. Les deux nœuds se répliquent quand même grâce à `EUREKA_PEER_URL`. En contrepartie, le tableau de bord classe toujours l'autre nœud dans `unavailable-replicas`, car il le cherche dans cette liste. Pour vérifier la réplication, comparer les services affichés sur 8761 et 8762.
- **Erreur de connexion dans les journaux Eureka au démarrage ?** Normal : chaque nœud cherche l'autre avant qu'il soit prêt, puis réessaie.
