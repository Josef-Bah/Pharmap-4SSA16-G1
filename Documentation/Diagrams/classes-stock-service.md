# Diagramme de classes : stock-service

**MS3** · Mohamed Rayen Souayah · base MySQL (`pharmap_stock`)

![Diagramme de classes de stock-service](classes-stock-service.png)

<details>
<summary>Version Mermaid (modifiable)</summary>

```mermaid
classDiagram
  direction LR
  class StockItem {
    +id: Long
    +pharmacyId: Long
    +drugId: Long
    +quantity: int
    +reservedQuantity: int
    +lowStockThreshold: int
    +version: long
    +lastUpdated: Instant
    +available() int
    +level() StockLevel
  }
  class StockMovement {
    +id: Long
    +stockItemId: Long
    +type: MovementType
    +quantity: int
    +reservationId: Long
    +note: String
    +createdAt: Instant
  }
  class StockHold {
    +id: Long
    +reservationId: Long
    +stockItemId: Long
    +quantity: int
    +status: HoldStatus
    +createdAt: Instant
    +expiresAt: Instant
    +resolvedAt: Instant
  }
  class OutboxEvent {
    +id: Long
    +routingKey: String
    +payload: String
    +createdAt: Instant
    +publishedAt: Instant
    +attempts: int
  }
  class MovementType {
    <<enumeration>>
    IN
    OUT
    HOLD
    RELEASE
  }
  class StockLevel {
    <<enumeration>>
    OUT_OF_STOCK
    LOW
    AVAILABLE
  }
  class HoldStatus {
    <<enumeration>>
    ACTIVE
    CONFIRMED
    RELEASED
    EXPIRED
  }
  StockItem "1" *-- "*" StockMovement : journal
  StockItem "1" *-- "*" StockHold : blocages
  StockMovement ..> MovementType
  StockItem ..> StockLevel
  StockHold ..> HoldStatus
```

</details>

> pharmacyId et drugId référencent pharmacy-service et drug-catalog-service : aucune clé étrangère inter-bases. OutboxEvent est écrit dans la même transaction que le stock, puis publié vers RabbitMQ.
