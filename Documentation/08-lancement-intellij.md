# Lancer reservation-service dans IntelliJ

Des configurations IntelliJ partagees sont disponibles dans `.run/` :

- `Eureka Server`
- `Reservation Service (8085 - XAMPP)` : mode integre, s'enregistre dans Eureka
- `Reservation Service (8086 - XAMPP)` : deuxieme instance pour les essais multi-instance

## Preparation

1. Ouvrir la racine du depot et importer les projets Maven sous `Backend/`.
2. Dans **File > Project Structure > Project**, choisir un JDK 17 comme Project SDK.
3. Demarrer MySQL depuis XAMPP. La base `pharmap_reservation` doit etre disponible sur le port `3306`, avec l'utilisateur configure pour le projet.
4. Lancer **Eureka Server** et attendre qu'il soit disponible sur `http://localhost:8761`.

La configuration IntelliJ Reservation contient l'URL de cette base et le dialecte MariaDB requis par XAMPP. Adapter `DB_USER` et `DB_PASSWORD` dans IntelliJ si les identifiants locaux sont differents.

## Lancement avec Eureka

Lancer **Reservation Service (8085 - XAMPP)**. Il utilise le profil par defaut et s'enregistre aupres d'Eureka sous `RESERVATION-SERVICE`. Il n'est pas necessaire de demarrer les autres microservices pour que cette instance apparaisse dans le registre.

Eureka : `http://localhost:8761`

Pour utiliser l'API Gateway, lancer egalement `ApiGatewayApplication`, puis envoyer les requetes a `http://localhost:8080/api/reservations/...`. L'instance reservation doit etre visible dans Eureka.

Swagger direct :

- `http://localhost:8085/swagger-ui/index.html`
- `http://localhost:8086/swagger-ui/index.html` pour la deuxieme instance

## Essais Swagger

- `GET /api/reservations/pharmacy/{pharmacyId}` : lecture des reservations d'une pharmacie.
- `GET /api/reservations/me` : fournir l'en-tete `X-Patient-Id`.
- `POST /api/reservations` : fournir l'en-tete `X-Patient-Id` et un corps valide, par exemple `{"pharmacyId":100,"drugId":200,"quantity":1,"prescriptionId":null}`.
- `PATCH /api/reservations/{id}/accept`, `/pickup` et `/cancel` : transitions metier d'une reservation existante.

Les operations de lecture et les transitions sur des reservations existantes peuvent etre testees sans lancer les services metier dependants. Une nouvelle reservation valide necessite `pharmacy-service`, `drug-catalog-service` et `stock-service`; `prescription-service` est aussi necessaire si le medicament demande une ordonnance. RabbitMQ doit etre actif pour transmettre les evenements.

Le profil `standalone` reste disponible pour les essais sans integrations; ne l'activez pas si l'instance doit apparaitre dans Eureka.

## Tests Maven

Dans la fenetre **Maven**, ouvrir le projet `reservation-service`, puis lancer **Lifecycle > test**. Les tests utilisent H2 et ne necessitent pas MySQL, Eureka ou RabbitMQ.
