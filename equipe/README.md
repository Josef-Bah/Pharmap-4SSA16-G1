# Intégration de l'équipe

Cette branche réunit les six microservices : chaque dossier de `Backend/` vient de la branche de son responsable, et
l'historique Git de chacun est conservé.

| Dossier | Responsable | Branche d'origine |
|---|---|---|
| `pharmacy-service`, Eureka, Config Server, Gateway, front, `notification-service` | Manel | `pharmacy-service-manel-ouni` |
| `drug-catalog-service` | Youssef | `drug-catalog-service-youssef-bahdoudi` |
| `stock-service`, page Stock, monitoring | Mohamed Rayen | `feature/stock-service-mohamed-rayen-souayah` |
| `prescription-service` | Mohamed Dhia | `prescription-service-mohamed-dhia-rached` |
| `reservation-service` | Mehdi | `reservation-service-Mehdi-Ben-Moussa` |

Deux services ont reçu les correctifs écrits par Manel (branche `pharmacy-service-manel-ouni`, dossier `equipe/`) :

- **drug-catalog-service** : la lecture du catalogue est publique, comme prévu dans la conception. `stock-service` consulte le catalogue pour des visiteurs sans jeton.
- **reservation-service** : le jeton est transmis aux appels OpenFeign et aux messages RabbitMQ, le blocage de stock porte le numéro de réservation, le retrait sort les boîtes du stock, et le disjoncteur ne compte plus les refus normaux (404, 409) comme des pannes.

Limite connue : la tâche qui expire les réservations après deux heures appelle `stock-service` sans jeton.
`stock-service` libère de son côté les blocages expirés.

## Vérifier toute l'application

```bash
docker compose up -d --build
docker compose --profile verification run --rm verification
```

Le script `verifier.mjs` passe par la Gateway : inscription dans Eureka, Swagger, 401 et 403, puis les scénarios alerte,
réservation, ordonnance et garde. Il se termine par `Tout est conforme.` ou par la liste des échecs.
