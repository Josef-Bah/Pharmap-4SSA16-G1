# drug-catalog-service

**MS2 · Référentiel des médicaments** : responsable : **Youssef Bahdoudi**

| | |
|---|---|
| Port | `8082` |
| Base de données | MySQL (`pharmap_drugcatalog`) : Docker sur le port 3308 ou XAMPP sur le port 3306 |
| Swagger UI | http://localhost:8082/swagger-ui.html |

## Responsabilités
- Tenir le référentiel des médicaments (nom commercial, DCI, forme, dosage, laboratoire, prix).
- Indiquer si un médicament nécessite une ordonnance.
- Gérer les catégories et les équivalences génériques.

## Entité implémentée
- **Drug** : id, brandName, dci, form, dosage, laboratory, requiresPrescription, price, status (AVAILABLE | WITHDRAWN), categoryId

La gestion persistante des catégories et des équivalences reste à implémenter. L'endpoint actuel
`GET /api/categories` renvoie une liste vide.

**Choix de la base :** Référentiel structuré avec relations (catégorie, équivalences auto-référencées), recherche et contraintes d'unicité ; données stables.

## Diagramme de classes

```mermaid
classDiagram
  direction LR
  class Drug {
    +id: Long
    +brandName: String
    +dci: String
    +form: String
    +dosage: String
    +laboratory: String
    +requiresPrescription: boolean
    +price: BigDecimal
    +status: DrugStatus
    +isGenericOf(other: Drug): boolean
    +withdraw(): void
  }
  class Category {
    +id: Long
    +name: String
  }
  class Equivalence {
    +id: Long
    +drugId: Long
    +equivalentDrugId: Long
  }
  class DrugStatus {
    <<enumeration>>
    AVAILABLE
    WITHDRAWN
  }
  Category "1" --> "*" Drug : classe
  Drug "1" *-- "*" Equivalence : génériques
  Drug ..> DrugStatus
```

> Une équivalence relie un médicament de référence à un générique (equivalentDrugId), dans les deux sens de recherche.

## Contrat d'API

| Méthode | URI | Codes de réponse | Description | Accès |
|---|---|---|---|---|
| GET | `/api/drugs?search=&category=` | 200, 400 | Rechercher des médicaments (category est un ID numérique optionnel) | public |
| GET | `/api/drugs/{id}` | 200, 404 | Détail d'un médicament | public |
| GET | `/api/categories` | 200 | Lister les catégories (actuellement vide) | public |
| POST | `/api/drugs` | 201, 400 | Ajouter un médicament (ID généré) | public |
| PUT | `/api/drugs/{id}` | 200, 400, 404 | Modifier un médicament | public |
| DELETE | `/api/drugs/{id}` | 204, 404 | Supprimer un médicament | public |

Exemple à envoyer avec `POST /api/drugs` dans Swagger :

```json
{
  "brandName": "Paracetamol Demo",
  "dci": "Paracetamol",
  "form": "Tablet",
  "dosage": "500 mg",
  "laboratory": "Demo Lab",
  "requiresPrescription": false,
  "price": 2.500,
  "status": "AVAILABLE"
}
```

Utiliser l'ID renvoyé pour `GET /api/drugs/{id}` et avec l'ID de pharmacie renvoyé par Pharmacy
pour créer un stock.

### Événements

| Sens | Événement (routing key) | Signification |
|---|---|---|
| publie | `drug.withdrawn` | Un médicament est retiré du marché |

Exemple de charge utile : `{ "type": "drug.withdrawn", "drugId": 10, "brandName": "Exemplo 500mg", "occurredAt": "2026-11-12T09:00:00Z" }`

## Interactions
- **Appelle (OpenFeign)** : aucun service
- **Appelé par** : `stock-service`, `prescription-service`, `reservation-service`
- **Publie** : `drug.withdrawn`
- **Consomme** : aucun événement
- **En cas de panne** : Service source : il n'appelle personne. Les appelants mettent en cache le strict minimum (nom, ordonnance requise) et appliquent un fallback si le catalogue est indisponible.

### Synchrone : Reservation interroge le catalogue

```mermaid
sequenceDiagram
  participant P0 as reservation-service
  participant P1 as drug-catalog-service
  P0->>P1: GET /api/drugs/10
  P1-->>P0: 200 {requiresPrescription: true}
  P0->>P1: GET /api/drugs/10/equivalents
  P1-->>P0: 200 [génériques]
```

### Asynchrone : retrait du marché

```mermaid
sequenceDiagram
  participant P0 as Admin
  participant P1 as drug-catalog
  participant P2 as RabbitMQ
  participant P3 as notification
  P0->>P1: PATCH /drugs/10/withdraw
  P1-->>P0: 200 OK (WITHDRAWN)
  P1-)P2: drug.withdrawn
  P2-)P3: consommé → abonnés
```

## Lancer le service

```bash
# 1. Démarrer la base et le broker (depuis la racine du dépôt)
docker compose up -d mysql-drugcatalog rabbitmq
# 2. Démarrer le service (ou depuis l'IDE)
cd Backend/drug-catalog-service
./mvnw spring-boot:run
```

Pour que `stock-service` puisse valider les médicaments via Eureka, démarrer Eureka sur le port
`8761`, puis XAMPP MySQL sur le port `3306`. Le profil `xampp` conserve l'enregistrement Eureka
et désactive uniquement Config Server :

```powershell
cd Backend\drug-catalog-service
mvn spring-boot:run "-Dspring-boot.run.profiles=xampp"
```
