# eureka-server

Annuaire (service discovery) de Pharmap. Chaque microservice s'y enregistre sous son nom
(`prescription-service`, `drug-catalog-service`…) ; la gateway et les clients OpenFeign trouvent
les instances par ce nom, jamais par une adresse écrite en dur.

Équipe : Manel Ouni, Youssef Bahdoudi, Mohamed Rayen Souayah, Mohamed Dhia Rached, Mehdi Ben Moussa.
Cette configuration (2 instances répliquées) : Mohamed Dhia Rached.

## Deux instances répliquées (haute disponibilité)

| Instance | Profil | Port | Nom d'hôte | Pair |
|---|---|---|---|---|
| 1 | `peer1` | 8761 | `localhost` | `http://127.0.0.1:8762/eureka/` |
| 2 | `peer2` | 8762 | `127.0.0.1` | `http://localhost:8761/eureka/` |

- Chaque instance s'enregistre chez l'autre et lui **réplique** son registre : un service enregistré
  sur 8761 apparaît aussi sur 8762 (section *DS Replicas* du tableau de bord).
- Eureka ne réplique pas vers une URL dont l'hôte est le sien : les deux instances tournent sur la
  même machine, d'où les deux noms `localhost` / `127.0.0.1`.
- Les clients déclarent les deux adresses :
  `defaultZone: http://localhost:8761/eureka/,http://127.0.0.1:8762/eureka/`.
  Si 8761 tombe, ils continuent avec 8762.
- Sans profil, une seule instance démarre sur 8761 (développement simple).

```bash
java -jar target/eureka-server-0.0.1-SNAPSHOT.jar --spring.profiles.active=peer1
java -jar target/eureka-server-0.0.1-SNAPSHOT.jar --spring.profiles.active=peer2
```

IntelliJ : deux configurations de lancement, *Active profiles* = `peer1` puis `peer2`.

## Plusieurs instances d'un même microservice

Les deux services les plus sollicités tournent en deux exemplaires, sur des ports différents.
L'`instance-id` contient le port, sinon Eureka n'afficherait qu'une instance.

| Service | Instances |
|---|---|
| `prescription-service` | 8084 et 8094 (`SERVER_PORT=8094`) |
| `drug-catalog-service` | 8082 et 8092 (`--server.port=8092`) |

## Actuator (observabilité)

Endpoints exposés : `health`, `info`, `metrics` (eureka-server, prescription-service, api-gateway).
`/actuator/health` de prescription-service détaille la base, RabbitMQ, Eureka et un indicateur
métier `prescriptionBacklog` (ordonnances en attente depuis plus de 24 h). Eureka utilise ce health
(`eureka.client.healthcheck.enabled=true`) pour afficher l'instance UP ou DOWN.

## Captures

Tableau de bord 8761 :

![Eureka 8761](Documentation/Screenshots/S5_01_eureka_dashboard_8761.png)

Tableau de bord 8762 (mêmes services, reçus par réplication) :

![Eureka 8762](Documentation/Screenshots/S5_01_eureka_dashboard_8762.png)

| Capture | Contenu |
|---|---|
| [S5_02](Documentation/Screenshots/S5_02_actuator_eureka_health.png) | `/actuator/health` d'Eureka 8761 |
| [S5_03](Documentation/Screenshots/S5_03_actuator_prescription_health.png) | `/actuator/health` de prescription-service 8084 |
| [S5_04](Documentation/Screenshots/S5_04_actuator_prescription_info.png) | `/actuator/info` de prescription-service |
| [S5_05](Documentation/Screenshots/S5_05_actuator_prescription_metrics.png) | `/actuator/metrics` de prescription-service |
| [S5_06](Documentation/Screenshots/S5_06_actuator_prescription_8094_health.png) | `/actuator/health` de la 2e instance (8094) |
