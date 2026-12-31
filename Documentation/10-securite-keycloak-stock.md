# 10. Sécurité Keycloak de stock-service (Homework S9)

Responsable : **Mohamed Rayen Souayah**. Périmètre : Keycloak, `stock-service`, l'API Gateway et le front.
Le conteneur Keycloak fait partie de [`docker-compose.stock.yml`](../docker-compose.stock.yml).

## Consigne et réponse

| Étape demandée | Réponse |
|---|---|
| Conteneur Keycloak et ordre de lancement | service `keycloak` ; `stock-service` et la Gateway attendent qu'il soit `service_healthy` |
| Configurer le realm par script | `keycloak/pharmap-realm.json`, importé par `--import-realm` |
| Démarrer et vérifier | voir « Démarrer » |
| `pom.xml` et configuration | `spring-boot-starter-security-oauth2-resource-server`, bloc `spring.security` des `application.yml` |
| Classes de configuration | `SecurityConfig` dans `stock-service` (servlet) et dans la Gateway (WebFlux) |
| Rôles Keycloak vers rôles Spring | `KeycloakRolesConverter` : `ADMIN` devient `ROLE_ADMIN` |
| Jeton dans les appels synchrones | `FeignAuthConfig` et `ResilienceConfig` |
| Jeton dans les appels asynchrones | `RabbitEventPublisher` (envoi) et `ReservationEventsListener` (réception) |
| Claim `iss` | `KC_HOSTNAME` dans le compose, `issuer-uri` et `jwk-set-uri` dans les services |
| Obtenir un jeton et tester | page « Sécurité » du front, ou PowerShell |

## Démarrer

```powershell
docker compose -f docker-compose.stock.yml up -d --build
```

| Adresse | Contenu |
|---|---|
| http://localhost:4200/securite | Contenu du jeton et test des droits |
| http://localhost:8180 | Console Keycloak (admin / admin), realm `pharmap` |
| http://localhost:8180/realms/pharmap/.well-known/openid-configuration | Configuration OIDC |

Le realm est commun au groupe : c'est le fichier de la branche `pharmacy-service-manel-ouni`, repris sans changement.

| Compte (mot de passe identique) | Rôle | Pharmacie (claim `pharmacyId`) |
|---|---|---|
| `patient` | PATIENT | |
| `pharmacien` | PHARMACIST | 1 |
| `admin` | ADMIN | toutes |

Ces mots de passe ne servent qu'à la démonstration locale. Après une modification du fichier JSON, supprimer le realm dans la console puis `docker restart keycloak` : l'import n'a lieu que si le realm n'existe pas.

## Droits

| Appel | Sans jeton | PATIENT | PHARMACIST | ADMIN |
|---|---|---|---|---|
| `GET /api/stocks?drugId=`, `POST /api/stocks/check-availability` | oui | oui | oui | oui |
| `POST /api/stocks/hold`, `/release` | 401 | oui | oui | oui |
| `GET /api/stocks/pharmacy/{id}`, `/summary`, `/{id}/movements` | 401 | 403 | sa pharmacie | oui |
| `PUT /api/stocks/{pharmacyId}/{drugId}`, `POST /confirm` | 401 | 403 | sa pharmacie | oui |
| `DELETE /api/stocks/{id}` | 401 | 403 | 403 | oui |
| Créer ou modifier une pharmacie, un médicament | 401 | 403 | 403 | oui |

La Gateway refuse d'abord les appels non publics sans jeton valide. `stock-service` vérifie ensuite lui-même le jeton, le rôle et la pharmacie (`StockAccess`) : l'appeler directement sur le port 8083 ne contourne rien. Dans le front, masquer un bouton n'est qu'un confort.

`pharmacy-service` et `drug-catalog-service` n'ont pas de contrôle propre dans cette branche. Leurs écritures sont protégées par la Gateway, et leurs ports ne sont pas publiés.

## Le claim `iss`

Le navigateur joint Keycloak par `localhost:8180`, les conteneurs par `keycloak:8080`. Sans réglage, l'émetteur changerait selon le chemin et les jetons seraient refusés.

- `KC_HOSTNAME=http://localhost:8180` fixe l'émetteur : `http://localhost:8180/realms/pharmap` dans tous les cas.
- `issuer-uri` contient cette valeur : elle est comparée au claim `iss`.
- `jwk-set-uri` contient l'adresse interne, où le service télécharge les clés publiques.

Le fichier `hosts` de Windows n'a donc pas besoin d'être modifié, contrairement à l'étape 8 du guide.

## Propagation du jeton

**Synchrone (OpenFeign).** `FeignAuthConfig` recopie le jeton dans chaque appel vers `pharmacy-service` et `drug-catalog-service`. Le circuit breaker exécute ces appels dans un autre thread, où le contexte de sécurité est vide. `DelegatingSecurityContextExecutorService` le transmet ; sans lui, le jeton serait perdu (vérifié par `FeignTokenRelayTest`).

**Asynchrone (RabbitMQ).**

1. L'événement est écrit dans l'outbox avec le jeton de l'utilisateur, car il est publié plus tard par une tâche planifiée.
2. Le relais l'envoie avec un en-tête `Authorization`, puis efface le jeton de la base.
3. À la réception de `reservation.cancelled`, le jeton est vérifié comme pour une requête HTTP (signature, expiration, `iss`). Un jeton absent ou invalide fait rejeter le message.
4. L'événement `stock.replenished` qui en découle porte à son tour le jeton du même utilisateur.

`reservation.expired` n'a pas de jeton : c'est une tâche planifiée qui le déclenche, sans utilisateur.

Limites à connaître : un jeton dure cinq minutes, donc un message resté plus longtemps en file est rejeté, et l'expiration automatique du blocage libère alors le stock. Le jeton est aussi lisible par toute personne ayant accès à la console RabbitMQ.

## Vérifier pendant la validation

**Dans le front** : page « Sécurité », bouton « Lancer les tests », sans compte puis avec chacun des trois comptes. Aucun test ne modifie de données. S'il n'y a pas encore de données, se connecter en `admin` et les charger dans « Pharmacies et médicaments ».

**En PowerShell** :

```powershell
function Get-Token($user) {
  $body = @{ grant_type = "password"; client_id = "pharmap-web"; username = $user; password = $user }
  (Invoke-RestMethod "http://localhost:8180/realms/pharmap/protocol/openid-connect/token" -Method Post -Body $body).access_token
}
function Test-Api($method, $path, $user) {
  $headers = @{}
  if ($user) { $headers.Authorization = "Bearer $(Get-Token $user)" }
  try { [int](Invoke-WebRequest "http://localhost:18080$path" -Method $method -Headers $headers -UseBasicParsing).StatusCode }
  catch { [int]$_.Exception.Response.StatusCode }
}
```

| Commande | Résultat |
|---|---|
| `Test-Api GET /api/stocks/pharmacy/1` | 401 : pas de jeton |
| `Test-Api GET /api/stocks/pharmacy/1 patient` | 403 : mauvais rôle |
| `Test-Api GET /api/stocks/pharmacy/1 pharmacien` | 200 : sa pharmacie |
| `Test-Api GET /api/stocks/pharmacy/2 pharmacien` | 403 : pas sa pharmacie |
| `Test-Api DELETE /api/stocks/0 pharmacien` | 403 : réservé à l'administrateur |
| `Test-Api DELETE /api/stocks/0 admin` | 404 : accès accordé, l'article 0 n'existe pas |

**Jeton dans RabbitMQ** : bloquer des unités dans « Réservations » avec le compte `patient`, noter le numéro, puis annuler par message :

```powershell
function Send-Cancel($reservationId, $user) {
  $headers = @{}
  if ($user) { $headers.Authorization = "Bearer $(Get-Token $user)" }
  $event = @{ routing_key = "reservation.cancelled"; payload_encoding = "string"; properties = @{ headers = $headers }
              payload = (@{ reservationId = $reservationId } | ConvertTo-Json -Compress) } | ConvertTo-Json -Depth 5
  $basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("guest:guest"))
  Invoke-RestMethod "http://localhost:15673/api/exchanges/%2F/pharmap.events/publish" -Method Post -Body $event `
    -ContentType "application/json" -Headers @{ Authorization = "Basic $basic" }
}
```

- `Send-Cancel 123` : les unités restent bloquées, le message est refusé (`jeton absent`).
- `Send-Cancel 123 patient` : les unités sont libérées.
- `docker logs stock-service-1` et `docker logs stock-service-2` : l'une des deux instances affiche `au nom de patient`.

## Tests automatiques

```powershell
cd Backend\stock-service
.\mvnw.cmd test
```

`StockSecurityTest` (droits), `FeignTokenRelayTest` (jeton synchrone), `ReservationEventsListenerTest` et `OutboxRelayTest` (jeton asynchrone), et `GatewaySecurityTest` dans `api-gateway`.

## Questions probables

- **401 ou 403 ?** 401 : le service ne sait pas qui appelle. 403 : il le sait, mais le rôle ne suffit pas.
- **Pourquoi vérifier le jeton deux fois ?** La Gateway filtre l'entrée. Le service reste protégé si on l'atteint autrement, et lui seul connaît ses règles métier.
- **Comment le service vérifie-t-il un jeton sans appeler Keycloak à chaque requête ?** Il télécharge les clés publiques une fois, puis contrôle la signature localement.
- **Pourquoi CSRF est-il désactivé ?** L'API n'utilise ni session ni cookie : le navigateur n'envoie jamais le jeton tout seul.
- **Que se passe-t-il pour les autres services ?** Un service qui appelle `/hold`, `/release` ou `/confirm` doit maintenant transmettre le jeton de l'utilisateur.
