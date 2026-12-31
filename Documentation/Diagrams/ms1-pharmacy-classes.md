# MS1 · pharmacy-service : diagramme de classes

Responsable : **Manel Ouni**. Image : [`ms1-pharmacy-classes.png`](ms1-pharmacy-classes.png)

```mermaid
classDiagram
  direction LR

  class PharmacyController {
    <<REST /api/pharmacies>>
    +list(city)
    +nearby(lat, lng, radius)
    +onDuty(date)
    +get(id)
    +create(PharmacyRequest)
    +update(id, PharmacyRequest)
    +delete(id)
    +addDuty(id, DutyRequest)
    +removeDuty(id, dutyId)
    +openingHours(id)
    +replaceOpeningHours(id, ...)
  }
  class PharmacyService {
    <<@Service @Transactional>>
    règles métier
    validation du rayon et des horaires
    unicité de la licence
  }
  class PharmacyRepository {
    <<JpaRepository>>
    +findByCityIgnoreCase...()
    +findInBoundingBox()
    +findOnDuty(date)
    +existsByLicenseNumber...()
  }
  class Pharmacy {
    <<Entity · table pharmacy>>
    +Long id
    +String name
    +String address
    +String city
    +double latitude
    +double longitude
    +String phone
    +String licenseNumber «unique»
    +String pharmacistKeycloakId
  }
  class OpeningHours {
    <<Entity · table opening_hours>>
    +Long id
    +DayOfWeek dayOfWeek
    +LocalTime openTime
    +LocalTime closeTime
  }
  class DutySchedule {
    <<Entity · table duty_schedule>>
    +Long id
    +LocalDate startDate
    +LocalDate endDate
  }
  class DutyChangedEvent {
    <<event · JSON>>
    +Action action  «ADDED | REMOVED»
    +Long pharmacyId
    +String pharmacyName
    +String city
    +LocalDate startDate
    +LocalDate endDate
    +Instant occurredAt
  }
  class DutyEventPublisher {
    <<@TransactionalEventListener AFTER_COMMIT>>
    +onDutyChanged(event)
  }

  PharmacyController --> PharmacyService
  PharmacyService --> PharmacyRepository
  PharmacyService ..> DutyChangedEvent : publie
  DutyEventPublisher ..> DutyChangedEvent : consomme
  DutyEventPublisher --> RabbitMQ : pharmap.events / pharmacy.duty.changed
  PharmacyRepository --> Pharmacy
  Pharmacy "1" *-- "0..*" OpeningHours : horaires
  Pharmacy "1" *-- "0..*" DutySchedule : gardes
```

`Pharmacy` est l'agrégat racine : horaires et gardes n'existent que par leur pharmacie (suppression en cascade). Les autres services ne référencent une pharmacie que par son **identifiant** (`pharmacyId`), jamais par une clé étrangère inter-bases.
