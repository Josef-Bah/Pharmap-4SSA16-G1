# Services de l'équipe dans le compose

`docker-compose.yml` construit les quatre services des coéquipiers depuis leur branche GitHub, à un commit précis.
Leurs branches ne sont ni copiées ni modifiées. Deux d'entre eux reçoivent un correctif, appliqué seulement pendant la
construction de l'image. **Chaque correctif est à reprendre par son responsable**, puis à supprimer d'ici.

| Correctif | Responsable | Ce qu'il corrige |
|---|---|---|
| `drug-catalog-service.patch` | Youssef | `GET /api/drugs` demandait un jeton, alors que la conception le dit public. `stock-service`, qui consulte le catalogue sans jeton, répondait 503. |
| `reservation-service.patch` | Mehdi | 1. Le jeton de l'appelant n'était transmis ni aux autres services (401) ni aux messages RabbitMQ. 2. Le stock était bloqué sans numéro de réservation, ce que `stock-service` refuse. 3. Le retrait ne sortait pas les boîtes du stock. 4. Le disjoncteur comptait les refus normaux (404, 409) comme des pannes et finissait par répondre 500 à tout le monde. |

Pour l'appliquer, son responsable copie le fichier à la racine du dépôt, sur sa branche, puis lance depuis cette racine :

```bash
git apply --directory=Backend/reservation-service reservation-service.patch
```

Limite connue, non corrigée : la tâche qui expire les réservations après deux heures appelle `stock-service` sans jeton.
`stock-service` libère de son côté les blocages expirés.

## Vérifier toute l'application

```bash
docker compose up -d
node equipe/verifier.mjs
```

Le script passe par la Gateway : inscription dans Eureka, Swagger, 401 et 403, puis les scénarios alerte, réservation,
ordonnance et garde. Il se termine par `Tout est conforme.` ou par la liste des échecs. Il efface ses alertes et ses
notifications, mais laisse deux médicaments, leur stock et l'historique des réservations.
