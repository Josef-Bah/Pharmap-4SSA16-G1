# 8. Conteneurisation : `prescription-service` et son environnement

Toute l'application démarre avec une seule commande : aucun Java, Maven, Node ou MySQL à installer, seulement Docker Desktop.

```powershell
docker compose up -d --build frontend
```

Demander `frontend` suffit : Compose démarre tout ce dont il dépend, dans l'ordre. Sous Windows : `scripts\1-DEMARRER.bat`,
puis `2-DONNEES.bat` (une seule fois) et `3-TESTER.bat`.

| Adresse | Rôle |
|---|---|
| http://localhost:4200 | Front Angular |
| http://localhost:8080/swagger-ui.html | Gateway et Swagger de tous les services (port `GATEWAY_PORT`) |
| http://localhost:8761 et http://localhost:8762 | Les deux Eureka |
| http://localhost:8180 | Keycloak (admin / admin) |
| http://localhost:15672 | RabbitMQ (guest / guest) |

**Port déjà pris ?** Copier `.env.example` en `.env` et changer le port (Oracle XE occupe souvent 8080). Seuls 4200 et 8180 sont
fixes : ils sont inscrits dans Keycloak.

## Ce qui est réalisé

| Point | Réalisation |
|---|---|
| Un `Dockerfile` par projet | `prescription-service`, `api-gateway`, `eureka-server`, `config-server`, `Frontend/pharmap-web` |
| Construction en deux étapes | étape 1 : Maven compile le `.jar` ; étape 2 : image finale avec le JRE et le `.jar` seulement, sans utilisateur root |
| Une base par microservice | 4 conteneurs MySQL, chacun avec son volume |
| Réseau | `pharmap_default` : les conteneurs se joignent par leur nom (`mysql-prescription:3306`), jamais par `localhost` |
| Configuration | variables d'environnement (`DB_URL`, `EUREKA_URL`, `RABBITMQ_HOST`, `KEYCLOAK_JWK_SET_URI`) : le même `.jar` tourne dans l'IDE et dans Docker |
| Ordre de lancement | `depends_on` + `condition: service_healthy` + un `healthcheck` par conteneur |
| Persistance | volumes nommés : `docker compose down` puis `up` conserve les données |
| Haute disponibilité | 2 Eureka répliqués, 2 instances de `prescription-service` sur la même base |
| Accès contrôlé | les microservices ne publient aucun port : on passe forcément par la Gateway |

Ordre obtenu :

```
MySQL x4, RabbitMQ, Keycloak, Eureka x2, config-server
  -> pharmacy, drug-catalog, stock
    -> prescription-service-1 (crée les tables) -> prescription-service-2
      -> api-gateway -> frontend
```

## Les services des autres membres

`pharmacy`, `drug-catalog` et `stock` sont appelés par OpenFeign. Leur code est encore dans la branche de chaque membre :
le compose les construit directement depuis GitHub, à un commit précis (`build: https://github.com/...git#<commit>:<dossier>`).
Leur code n'est ni copié ni modifié ici. Après fusion dans `develop`, remplacer l'adresse par `./Backend/<service>`.

## Vérifier

| Test | Résultat observé |
|---|---|
| `docker compose ps` | 16 conteneurs `healthy` en 2 minutes environ (images déjà construites) |
| `docker stop pharmap-prescription-service-1` | quelques réponses 503 du circuit breaker (une dizaine de secondes), puis la 2e instance répond |
| `docker compose down` puis `up` | les ordonnances sont conservées |

## Pièges rencontrés

- **RabbitMQ `.erlang.cookie: eacces`** : un healthcheck lancé trop tôt crée le cookie en root et RabbitMQ ne démarre plus.
  Le healthcheck attend donc que le cookie existe.
- **MySQL « prêt » trop tôt** : pendant l'initialisation il ne répond que sur le socket local ; le healthcheck teste `127.0.0.1` (TCP).
- **Eureka** : deux instances d'un même service doivent avoir un `instance-id` différent, sinon l'une remplace l'autre.
