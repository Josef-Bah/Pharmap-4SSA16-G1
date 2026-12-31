# Atelier Keycloak — securite Pharmap

## 1. Configuration livree

- Keycloak 26 importe le realm `pharmap` depuis `keycloak/realm-export.json`.
- Le Gateway et les six microservices valident les JWT comme resource servers.
- `realm_access.roles` est converti en authorities Spring `ROLE_*`.
- Toutes les routes metier exigent un JWT. Swagger/OpenAPI et les endpoints Actuator `health`/`info` restent publics.
- Un utilisateur peut lire et gerer ses propres alertes. La creation de medicaments, de pharmacies et la mise a jour du stock sont reservees au role `PHARMACIST` ou `ADMIN`. La suppression et la creation manuelle de notifications sont reservees a `ADMIN`.
- Les appels Feign transmettent le bearer token valide de la requete courante. Le Gateway conserve le header `Authorization` en routant vers les microservices.
- Les evenements du outbox Catalog conservent le bearer token chiffre en AES-GCM jusqu'a confirmation RabbitMQ. Seul un token encore valide est ajoute au message; il est retire de l'outbox apres confirmation. Un token expire est ignore afin que la livraison metier ne soit pas bloquee.

Les comptes et mots de passe du realm sont des identifiants de demonstration uniquement. Ne reutilisez pas ces valeurs en dehors du poste local.

| Compte | Mot de passe local | Roles |
|---|---|---|
| `pharmap-user` | `PharmapUser123!` | `USER` |
| `pharmap-pharmacist` | `PharmapPharmacist123!` | `USER`, `PHARMACIST` |
| `pharmap-admin` | `PharmapAdmin123!` | `USER`, `PHARMACIST`, `ADMIN` |

## 2. Demarrage dans le bon ordre

Les applications Spring sont lancees depuis IntelliJ; elles ne sont pas encore des services Docker Compose. Demarrer d'abord Keycloak et les dependances:

```powershell
docker compose up -d keycloak mysql-drugcatalog mysql-stock mysql-pharmacy mongodb rabbitmq
docker compose ps keycloak
```

Attendre que Keycloak soit `healthy`. Son tableau de bord est sur `http://localhost:8180/admin/`; le compte administrateur local par defaut est `admin` / `admin`. Ensuite lancer:

1. Eureka (`http://localhost:8761`).
2. Les microservices necessaires, dont Drug Catalog, Stock, Pharmacy et Notification.
3. API Gateway (port `8080`).

Le realm `pharmap` est importe automatiquement au premier demarrage. Un realm deja present n'est pas ecrase par `--import-realm`; utiliser l'Admin Console pour le mettre a jour sans supprimer les volumes MySQL/RabbitMQ.

## 3. Cle d'encryption de l'outbox

Le Catalog doit recevoir une cle privee de 32 octets, encodee en Base64, avant de traiter une mutation qui publie un evenement. Generer une cle locale dans PowerShell:

```powershell
$keyBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($keyBytes)
$key = [Convert]::ToBase64String($keyBytes)
$rng.Dispose()
$key
```

Ajouter cette valeur comme variable d'environnement `PHARMAP_TOKEN_ENCRYPTION_KEY` dans la configuration IntelliJ `DrugCatalogServiceApplication`. Pour `mvnw.cmd`, definir d'abord `$env:PHARMAP_TOKEN_ENCRYPTION_KEY = '<valeur generee>'` dans le terminal.

Ne pas committer la cle, ne pas la reutiliser sur un autre environnement et ne pas la faire tourner tant qu'il reste des evenements non publies dans l'outbox. RabbitMQ local n'est pas configure en TLS; ne pas utiliser ces messages bearer en production sans chiffrement du transport et durcissement des acces au broker.

## 4. Obtenir un jeton de demonstration

Le client `pharmap-client` active le flux mot de passe pour les tests locaux Postman. Exemple PowerShell:

```powershell
$form = @{
  client_id = 'pharmap-client'
  grant_type = 'password'
  username = 'pharmap-user'
  password = 'PharmapUser123!'
  scope = 'openid'
}
$tokenResponse = Invoke-RestMethod `
  -Method Post `
  -Uri 'http://localhost:8180/realms/pharmap/protocol/openid-connect/token' `
  -ContentType 'application/x-www-form-urlencoded' `
  -Body $form
$accessToken = $tokenResponse.access_token
```

Le `iss` du jeton et l'issuer configure dans chaque application doivent etre exactement `http://localhost:8180/realms/pharmap`. Le `jwk-set-uri` est egalement configure explicitement: les applications peuvent demarrer sans joindre Keycloak, mais toute requete portant un JWT doit pouvoir joindre son endpoint de cles.

Pour Postman, selectionner **Authorization > Bearer Token** et coller `$accessToken`. La collection [Pharmap-API-Gateway.postman_collection.json](./Postman/Pharmap-API-Gateway.postman_collection.json) utilise la variable `accessToken`.

## 5. Verifier authentication et droits

Utiliser le Gateway pour tous les tests:

1. Sans header, envoyer `GET http://localhost:8080/api/drugs` : attendu `401 Unauthorized`.
2. Avec le jeton `pharmap-user`, repeter le GET : attendu `200 OK`.
3. Avec `pharmap-user`, envoyer `DELETE http://localhost:8080/api/drugs/{id}` : attendu `403 Forbidden`. Cette regle s'applique aussi aux categories.
4. Avec `pharmap-pharmacist`, essayer `POST /api/drugs` avec un corps valide : autorise. Avec `pharmap-user`, la meme mutation retourne `403`.
5. Avec `pharmap-admin`, supprimer uniquement un enregistrement de test : autorise (`204 No Content` si l'ID existe).
6. Avec un jeton `pharmap-user`, tester `GET /api/alerts/me` puis `GET /api/notifications/me`. Ces routes utilisent le `sub` du JWT; aucun identifiant de patient/utilisateur n'est accepte depuis la query string ou le corps.
7. Depuis le Swagger centralise `http://localhost:8080/swagger-ui.html`, utiliser **Authorize** et coller le jeton pour executer les operations protegees. Les specifications restent publiques.

Un token d'un autre issuer, invalide ou expire retourne `401`. Un token valide mais sans role requis retourne `403`. Les appels Catalog -> Stock/Pharmacy par Feign transmettent le meme bearer token, que les services cibles valident a leur tour.

## 6. Configuration et limites de securite

L'issuer et l'URL JWK peuvent etre adaptes par `KEYCLOAK_ISSUER_URI` et `KEYCLOAK_JWK_SET_URI`. Les valeurs par defaut correspondent au lancement local depuis IntelliJ. En cas de deploiement Docker des applications, choisir une URL d'issuer joignable depuis tous les conteneurs et conserver exactement cette URL dans le claim `iss`.

Le flux password est active uniquement pour le client de demonstration. En production, utiliser Authorization Code avec PKCE, des secrets gerees hors du depot, HTTPS, des politiques d'acces plus fines et des comptes de service dedies pour les traitements asynchrones de longue duree.
