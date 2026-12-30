# pharmacy-service

**MS1 · Pharmacies, localisation et gardes** : responsable : **Manel Ouni**

| | |
|---|---|
| Port | `8081` |
| Base de données | MySQL (`pharmap_pharmacy`) : Docker sur le port 3307 ou XAMPP sur le port 3306 |
| Swagger UI | http://localhost:8081/swagger-ui.html |

## Responsabilités
- Gérer les pharmacies (identité, adresse, coordonnées GPS, téléphone, licence).
- Les horaires d'ouverture, les gardes et la recherche géographique restent à implémenter.

## Entité implémentée
- **Pharmacy** : id, name, address, city, latitude, longitude, phone, licenseNumber, pharmacistKeycloakId

**Choix de la base :** Données relationnelles (pharmacie → horaires → gardes) avec intégrité référentielle ; requêtes par ville, date et zone géographique.

## Diagramme de classes

```mermaid
classDiagram
  direction LR
  class Pharmacy {
    +id: Long
    +name: String
    +address: String
    +city: String
    +latitude: double
    +longitude: double
    +phone: String
    +licenseNumber: String
    +pharmacistKeycloakId: String
    +isOpenAt(dateTime): boolean
    +distanceTo(lat, lng): double
  }
  class OpeningHours {
    +id: Long
    +dayOfWeek: DayOfWeek
    +openTime: LocalTime
    +closeTime: LocalTime
  }
  class DutySchedule {
    +id: Long
    +startDate: LocalDate
    +endDate: LocalDate
    +covers(date): boolean
  }
  class DayOfWeek {
    <<enumeration>>
    MONDAY
    TUESDAY
    …
    SUNDAY
  }
  Pharmacy "1" *-- "*" OpeningHours : horaires
  Pharmacy "1" *-- "*" DutySchedule : gardes
  OpeningHours ..> DayOfWeek
```

> pharmacistKeycloakId référence l'utilisateur Keycloak du pharmacien (identité gérée par Keycloak, pas de table utilisateur ici).

## Contrat d'API

| Méthode | URI | Codes de réponse | Description | Accès |
|---|---|---|---|---|
| GET | `/api/pharmacies?city=` | 200 | Lister / filtrer les pharmacies | public |
| GET | `/api/pharmacies/{id}` | 200, 404 | Détail d'une pharmacie | public |
| POST | `/api/pharmacies` | 201, 400 | Créer une pharmacie (ID généré) | public |
| PUT | `/api/pharmacies/{id}` | 200, 400, 404 | Modifier une pharmacie | public |
| DELETE | `/api/pharmacies/{id}` | 204, 404 | Supprimer une pharmacie | public |

Exemple à envoyer avec `POST /api/pharmacies` dans Swagger :

```json
{
  "name": "Pharmacie Centrale",
  "address": "10 avenue Habib Bourguiba",
  "city": "Tunis",
  "latitude": 36.8008,
  "longitude": 10.1800,
  "phone": "71123456",
  "licenseNumber": "PH-001",
  "pharmacistKeycloakId": "pharmacist-demo"
}
```

La réponse contient l'ID généré. Utiliser cet ID ainsi que l'ID d'un médicament existant pour créer un stock.

### Événements

| Sens | Événement (routing key) | Signification |
|---|---|---|
| publie | `pharmacy.duty.changed` | Le planning de garde d'une pharmacie a changé |

Exemple de charge utile : `{ "type": "pharmacy.duty.changed", "pharmacyId": 12, "from": "2026-11-14", "to": "2026-11-15" }`

## Interactions
- **Appelle (OpenFeign)** : aucun service
- **Appelé par** : `stock-service`, `prescription-service`, `reservation-service`
- **Publie** : `pharmacy.duty.changed`
- **Consomme** : aucun événement
- **En cas de panne** : Service source : il n'appelle personne, donc aucune dépendance en cas de panne. S'il est indisponible, les appelants utilisent un fallback (voir leurs sections).

### Synchrone : Stock vérifie une pharmacie

```mermaid
sequenceDiagram
  participant P0 as stock-service
  participant P1 as pharmacy-service
  P0->>P1: GET /api/pharmacies/12
  P1-->>P0: 200 {name, city, phone}
  P0->>P1: GET /api/pharmacies/999
  P1-->>P0: 404 Not Found
```

### Asynchrone : changement de garde

```mermaid
sequenceDiagram
  participant P0 as Pharmacien
  participant P1 as pharmacy-service
  participant P2 as RabbitMQ
  participant P3 as notification
  P0->>P1: POST /pharmacies/12/duties
  P1-->>P0: 201 Created
  P1-)P2: pharmacy.duty.changed
  P2-)P3: consommé → patients
```

## Lancer le service

```bash
# 1. Démarrer la base et le broker (depuis la racine du dépôt)
docker compose up -d mysql-pharmacy rabbitmq
# 2. Démarrer le service (ou depuis l'IDE)
cd Backend/pharmacy-service
./mvnw spring-boot:run
```

Pour que `stock-service` puisse valider les pharmacies via Eureka, démarrer Eureka sur le port
`8761`, puis XAMPP MySQL sur le port `3306`. Le profil `xampp` conserve l'enregistrement Eureka
et désactive uniquement Config Server :

```powershell
cd Backend\pharmacy-service
mvn spring-boot:run "-Dspring-boot.run.profiles=xampp"
```
