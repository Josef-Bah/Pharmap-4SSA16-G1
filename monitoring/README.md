# Monitoring de stock-service

```bash
docker compose --profile monitoring up -d
```

| Adresse | Contenu |
|---|---|
| http://localhost:3000 | Grafana : tableau de bord « stock-service » (sans compte, ou admin / admin) |
| http://localhost:9090/targets | Prometheus : les deux instances doivent être `UP` |

1. Chaque instance publie ses mesures sur `/actuator/prometheus` (dépendance `micrometer-registry-prometheus`).
2. Prometheus les lit toutes les 5 secondes (`prometheus.yml`).
3. Grafana les affiche : instances en service, répartition des requêtes, codes HTTP, temps de réponse, mémoire.

**Démonstration** : lancer la page « Répartition de charge » du front, puis `docker stop pharmap-stock-service-2`.
Le tableau de bord montre l'instance arrêtée, et les requêtes continuent sur l'autre.
