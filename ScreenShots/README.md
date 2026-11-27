# Captures de l'exercice

Captures réalisées sur l'environnement local avec Eureka, le service de réservation et XAMPP/MariaDB.

| Fichier | Contenu |
|---|---|
| `01-tables-reservation.png` | Structure de `pharmap_reservation` dans phpMyAdmin : `reservations`, `reservation_status_history`, `reservation_stock_holds` |
| `02-eureka-two-instances.png` | Deux instances du service de réservation sur les ports 8085 et 8086 |
| `03-actuator-health-up.png` | Santé de l'instance principale : MySQL et Eureka `UP` |
| `04-actuator-health-down-rabbitmq.png` | Exemple de statut `DOWN` quand RabbitMQ est absent sur la seconde instance |
| `05-actuator-info.png` | Informations du service via Actuator |
| `06-actuator-metrics.png` | Métriques exposées par Actuator |
| `07-swagger-reservation-api.png` | Endpoints REST documentés dans Swagger UI |

`04-actuator-health-down-rabbitmq.png` illustre volontairement le diagnostic en cas d'indisponibilité du broker. Pour une démonstration entièrement `UP`, démarrer RabbitMQ avant le service, puis refaire la capture.
