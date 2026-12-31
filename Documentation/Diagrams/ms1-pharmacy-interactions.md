# MS1 · pharmacy-service : interactions (exemples synchrone et asynchrone)

Responsable : **Manel Ouni**. Image : [`ms1-pharmacy-interactions.png`](ms1-pharmacy-interactions.png)

```mermaid
sequenceDiagram
  autonumber
  actor Ph as Pharmacien
  participant GW as API Gateway
  participant STS as stock-service (MS3)
  participant PHS as pharmacy-service (MS1)
  participant DB as MySQL pharmap_pharmacy
  participant MQ as RabbitMQ (pharmap.events)
  participant NS as notification-service

  rect rgb(235, 245, 255)
  Note over STS,PHS: Exemple SYNCHRONE (OpenFeign + Resilience4j) : MS1 est appelé
  Ph->>GW: PUT /api/stocks/{pharmacyId}/{drugId}
  GW->>STS: route lb://stock-service
  STS->>PHS: Feign GET /api/pharmacies/{pharmacyId} (la pharmacie existe-t-elle ?)
  alt 200 OK
    PHS-->>STS: pharmacie
    STS-->>GW: 200 stock mis à jour
  else 404
    PHS-->>STS: 404 Not Found
    STS-->>GW: 404 pharmacie inconnue
  else pharmacy-service indisponible (timeout / circuit ouvert)
    STS-->>GW: 503 « réessayez » (fallback, aucune écriture)
  end
  end

  rect rgb(255, 243, 230)
  Note over PHS,NS: Exemple ASYNCHRONE (RabbitMQ) : MS1 publie
  Ph->>GW: POST /api/pharmacies/{id}/duties
  GW->>PHS: route lb://pharmacy-service
  PHS->>DB: INSERT duty_schedule (transaction)
  DB-->>PHS: commit
  PHS-->>Ph: 201 Created (sans attendre RabbitMQ)
  PHS-)MQ: pharmacy.duty.changed {action: ADDED, pharmacyId, startDate, endDate}
  MQ-)NS: consomme l'événement
  NS->>NS: notification « changement de garde » (MongoDB)
  end
```

## Pourquoi ces modes ?

| Interaction | Mode | Justification |
|---|---|---|
| `stock-service`, `prescription-service`, `reservation-service` → MS1 : « cette pharmacie existe-t-elle ? » | **Synchrone** (OpenFeign) | L'appelant a besoin de la réponse **tout de suite** pour accepter ou refuser sa propre requête. |
| MS1 → `notification-service` : « une garde a changé » | **Asynchrone** (RabbitMQ) | Personne n'attend le résultat : MS1 répond au pharmacien sans dépendre de la notification, et si `notification-service` est en panne les messages attendent dans la file. |

## Si MS1 tombe en panne

MS1 **n'appelle aucun service** : il n'a donc aucune dépendance qui puisse le bloquer. Ce sont ses appelants qui se protègent (circuit breaker + fallback 503, aucune écriture sans pharmacie vérifiée). Si **RabbitMQ** est indisponible, la requête du pharmacien réussit quand même : la publication a lieu **après le commit** et un échec est seulement journalisé (au mieux, sans file d'attente de reprise).
