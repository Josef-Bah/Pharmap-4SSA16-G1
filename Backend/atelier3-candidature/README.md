# Atelier 3 — Communication synchrone et asynchrone

Projet Spring Boot isolé pour le microservice Candidature et ses services fournisseurs de démonstration. Il ne modifie pas le projet Pharmap existant.

## Ports et Eureka

Le registre Eureka Pharmap existant écoute déjà sur `8763`. Les ports `8081`, `8082` et `8085` sont utilisés par Pharmap; ils restent inchangés. Pour éviter tout conflit, ce projet utilise :

| Service | Identifiant Eureka | Port |
|---|---|---:|
| Candidat, instance 1 | `CANDIDAT` | 8091 |
| Candidat, instance 2 (bonus) | `CANDIDAT` | 8092 |
| Job | `JOB` | 8093 |
| Candidature | `CANDITATURE` | 8094 |
| Eureka réutilisé | `EUREKA-SERVER` | 8763 |

`Candidature` appelle les services par leurs identifiants Eureka avec OpenFeign. Aucun URL de service ni port fournisseur n'est codé dans `CandidatClient` ou `JobClient`.

## Démarrer les services

Prérequis : Java 17+, RabbitMQ déjà configuré sur `localhost:5672`, MySQL, et Eureka disponible sur `http://localhost:8763`. Le wrapper Maven inclus (`mvnw.cmd`) évite d'installer Maven.

Le schéma MySQL Job par défaut est `jobdb` sur `localhost:3306` (utilisateur `root`, mot de passe vide). Créer le schéma s'il n'existe pas :

```sql
CREATE DATABASE jobdb;
```

Sinon, définir `JOB_DB_URL`, `JOB_DB_USERNAME` et `JOB_DB_PASSWORD` dans le terminal. Candidat doit démarrer avant Job et Candidature : il déclare les files RabbitMQ durables.

Depuis la racine `atelier3-candidature`, dans des terminaux séparés :

```powershell
# Terminal 1 : Candidat
$env:SERVER_PORT = "8091"
.\mvnw.cmd -pl candidat-service -am spring-boot:run

# Terminal 2 : Job
$env:SERVER_PORT = "8093"
.\mvnw.cmd -pl job-service -am spring-boot:run

# Terminal 3 : Candidature
$env:SERVER_PORT = "8094"
.\mvnw.cmd -pl candidature-service -am spring-boot:run

# Optionnel : seconde instance Candidat (round robin Eureka)
$env:SERVER_PORT = "8092"
.\mvnw.cmd -pl candidat-service -am spring-boot:run
```

Les services doivent apparaître dans [Eureka](http://localhost:8763/) sous `CANDIDAT` (deux instances), `JOB` et `CANDITATURE`. Swagger est disponible sur :

- Candidature : http://localhost:8094/swagger-ui/index.html
- Candidat : http://localhost:8091/swagger-ui/index.html
- Job : http://localhost:8093/swagger-ui/index.html

Le port renvoyé dans `candidate.servicePort` montre quelle instance Candidat a répondu à un appel Feign.

## Captures de validation

| Vérification | Capture |
|---|---|
| Eureka : CANDIDAT (2 instances), JOB et CANDITATURE | ![Eureka registrations](Documentation/Screenshots/eureka-dashboard.png) |
| Swagger UI et endpoints Candidature | ![Candidature Swagger UI](Documentation/Screenshots/candidature-swagger.png) |
| RabbitMQ : files durables et consumer Candidat | À capturer dans RabbitMQ Management |
| POST Job et notification publiée | À capturer dans Postman et les consoles |
| POST réussi (`201 Created`) | ![Successful application creation](Documentation/Screenshots/post-201-created.png) |
| POST dupliqué (`409 Conflict`) | ![Duplicate application conflict](Documentation/Screenshots/post-409-conflict.png) |
| Décision ACCEPTED/REJECTED et notification consommée | À capturer dans Postman et la console Candidat |

## API Candidature

Base URL : `http://localhost:8094/mic3/candidature/applications`

| Méthode | URI | Résultat principal |
|---|---|---|
| GET | `/mic3/candidature/applications?candidateId=&jobId=` | Liste filtrable |
| GET | `/mic3/candidature/applications/candidate/{candidateId}` | Historique après validation par Candidat |
| GET | `/mic3/candidature/applications/job/{jobId}` | Candidatures après validation par Job |
| GET | `/mic3/candidature/applications/{id}` | Détail enrichi avec candidat et job |
| POST | `/mic3/candidature/applications` | Création `201` |
| PUT | `/mic3/candidature/applications/{id}` | Modification de la motivation et de la date |
| PATCH | `/mic3/candidature/applications/{id}/decision` | Décision sur une candidature en attente |
| DELETE | `/mic3/candidature/applications/{id}` | Suppression `204` |

Une candidature créée reçoit le statut `PENDING`. La décision est définitive : seul un statut `ACCEPTED` ou `REJECTED` peut être appliqué, et uniquement une fois.

Exemple de création :

```powershell
$body = @{
  candidateId = 1
  jobId = 1
  motivation = "Je souhaite rejoindre votre équipe."
} | ConvertTo-Json

Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8094/mic3/candidature/applications" `
  -ContentType "application/json" -Body $body

# Décider une candidature existante (remplacer 1 par son identifiant)
Invoke-RestMethod -Method Patch `
  -Uri "http://localhost:8094/mic3/candidature/applications/1/decision" `
  -ContentType "application/json" -Body '{"status":"ACCEPTED"}'
```

Job expose aussi `POST http://localhost:8093/api/jobs` avec le corps JSON :

```json
{
  "name": "Développeur Java",
  "description": "Développement de microservices",
  "available": true,
  "date": "2026-11-16",
  "categoryId": 1
}
```

Le service retourne `201 Created`, persiste l'offre dans MySQL et publie le texte `Nouvelle offre disponible : Développeur Java` dans `jobQueue`.

## Scénarios asynchrones RabbitMQ

Les trois files (`jobQueue`, `applicationQueue` et `applicationDecisionQueue`) sont durables et déclarées côté Candidat. Les producteurs envoient des `String`, sans DTO RabbitMQ ni conversion JSON personnalisée.

1. Job crée une offre → Candidat consomme `jobQueue` et affiche la nouvelle offre.
2. Candidature enregistre une demande → Candidat consomme `applicationQueue` et affiche l'offre et le candidat concernés.
3. Candidature accepte ou rejette une demande → Candidat consomme `applicationDecisionQueue` et affiche la décision.

Dans RabbitMQ Management, vérifie les files et leurs consommateurs. Pour tester la mise en attente, arrête uniquement Candidat, crée un Job, puis vérifie `Ready = 1` sur `jobQueue`; redémarre Candidat et vérifie que le message est affiché et que `Ready` revient à `0`.

Règles et erreurs :

- candidat ou job absent : `404`;
- job indisponible ou candidature déjà existante pour le couple candidat/job : `409`;
- motivation invalide ou date future : `400`;
- service distant indisponible : `503`;
- réponse distante illisible/inattendue : `502`.

La date est fixée au jour courant si elle est omise. La base H2 locale persiste les candidatures sous `candidature-service/data/`; les tests utilisent une base mémoire et n'ont besoin d'aucune infrastructure.

Les fournisseurs de démonstration exposent `GET /mic1/candidates/{id}` et `GET /api/jobs/{id}`. Le candidat `1` et le job `1` sont valides et disponibles; le job `2` est volontairement indisponible pour tester le conflit `409`.

## Tests

```powershell
.\mvnw.cmd clean test
```

Les tests couvrent les APIs fournisseurs, la création et l'enrichissement d'une candidature, les filtres, la mise à jour/suppression, les doublons, les jobs indisponibles, les ressources distantes absentes et les dates futures.
Le fallback d'indisponibilité de Job a aussi été vérifié en runtime : Candidature répond `503`, puis Job a été relancé sur `8093`.
La dernière exécution ciblée de `.\mvnw.cmd -pl candidat-service,job-service,candidature-service -am test` a réussi : 27 tests, aucun échec.

## Publication GitHub

Le projet est prêt à être versionné avec ce README et son `.gitignore`. Aucun dépôt GitHub distant n'est configuré dans l'espace de travail actuel; la publication distante reste à faire dans le dépôt GitHub choisi.
