# 9. Sécurité Keycloak : `pharmacy-service`

Périmètre : Keycloak et son realm, `pharmacy-service`, la Gateway et les écrans Pharmacies du front.
Les autres microservices n'ont pas encore leur propre contrôle (voir « Sécuriser un autre microservice »).

## Démarrer

```powershell
docker compose up -d --build frontend
```

Keycloak démarre en parallèle de MySQL, RabbitMQ et Eureka. `pharmacy-service` puis la Gateway attendent qu'il soit prêt
(`depends_on` avec `condition: service_healthy`). Au premier lancement, il importe `keycloak/pharmap-realm.json`.

| Adresse | Rôle |
|---|---|
| http://localhost:8180 | Console Keycloak (admin / admin, realm `master`), puis choisir le realm `pharmap` |
| http://localhost:8180/realms/pharmap/.well-known/openid-configuration | Configuration OIDC du realm |
| http://localhost:4200 | Front, bouton « Se connecter » |

## Contenu du realm `pharmap`

| Élément | Valeur |
|---|---|
| Client | `pharmap-web` : public, connexion par le navigateur avec PKCE, et *Direct access grants* pour les tests |
| Rôles | `PATIENT`, `PHARMACIST`, `ADMIN` |
| Comptes de démonstration | `patient` / `patient`, `pharmacien` / `pharmacien`, `admin` / `admin` |
| Claim `pharmacyId` | Pharmacie gérée par le pharmacien (1 pour le compte de démonstration), modifiable par un administrateur seulement |

Ces mots de passe ne servent qu'à la démonstration locale.

L'import n'a lieu que si le realm n'existe pas encore. Pour prendre en compte une modification du fichier JSON, supprimer
le realm `pharmap` dans la console, puis `docker compose restart keycloak`.

## Étapes de l'atelier

| Étape | Réalisation |
|---|---|
| Conteneur Keycloak et ordre de lancement | service `keycloak` du compose, avec healthcheck |
| Realm par script | `keycloak/pharmap-realm.json`, option `--import-realm` |
| Dépendance et configuration | `spring-boot-starter-security-oauth2-resource-server` dans les `pom.xml` ; `issuer-uri` et `jwk-set-uri` dans les `application.yml` |
| Classes de configuration | `SecurityConfig` dans `pharmacy-service` (servlet) et dans la Gateway (WebFlux) |
| Rôles Keycloak vers rôles Spring | `KeycloakRolesConverter` : `realm_access.roles` `ADMIN` devient `ROLE_ADMIN` |
| Jeton dans les appels asynchrones | `TokenRelayPostProcessor` : en-tête `Authorization` de chaque message RabbitMQ |
| Claim `iss` | `KC_HOSTNAME` dans le compose (voir ci-dessous) |

## Droits

| Action | Sans jeton | PATIENT | PHARMACIST | ADMIN |
|---|---|---|---|---|
| Consulter (tous les `GET`) | 200 | 200 | 200 | 200 |
| Modifier une pharmacie, ses horaires, ses gardes | 401 | 403 | la sienne ; sinon 403 | oui |
| Créer ou supprimer une pharmacie | 401 | 403 | 403 | oui |
| Lire ou changer `pharmacistKeycloakId` | non | non | non | oui |

Deux contrôles se suivent : la Gateway refuse tout appel non public sans jeton valide, puis le service vérifie lui-même le
jeton, le rôle et la pharmacie. Masquer les boutons dans le front n'est qu'un confort.

La Gateway laisse passer sans jeton les `GET` publics de [5. API REST](05-api-rest.md) : `/api/pharmacies/**`, `/api/drugs/**`,
`/api/categories/**` et `/api/stocks`. **Toutes les autres routes de l'équipe demandent maintenant un jeton.**

## Le claim `iss`

Un service n'accepte un jeton que si son claim `iss` est exactement celui qu'il attend. Le navigateur joint Keycloak par
`localhost:8180`, les conteneurs par `keycloak:8080` : sans réglage, l'émetteur changerait selon le chemin.

- `KC_HOSTNAME: http://localhost:8180` fixe l'émetteur : `http://localhost:8180/realms/pharmap` dans tous les cas.
- `issuer-uri` contient cette valeur, comparée au claim `iss`.
- `jwk-set-uri` contient l'adresse interne `http://keycloak:8080/...`, où le service télécharge les clés publiques.

Ailleurs que sur `localhost`, `PUBLIC_KEYCLOAK_URL` et `PUBLIC_FRONT_URL` (`.env`) règlent ensemble l'émetteur, les services, le front
et les adresses de retour du realm.

Il n'y a donc pas besoin de modifier le fichier `hosts` de Windows.

## Vérifier pendant la validation

**Dans le front.** Se connecter, ouvrir « Sécurité », puis « Lancer les tests » : la page affiche le contenu du jeton et compare, sans jeton
puis avec, les réponses de la Gateway aux droits attendus. À refaire avec chaque compte de démonstration ; rien n'est modifié.

**En ligne de commande.** Obtenir un jeton (PowerShell) :

```powershell
function Get-Token($u) { (Invoke-RestMethod "http://localhost:8180/realms/pharmap/protocol/openid-connect/token" -Method Post -Body @{ grant_type="password"; client_id="pharmap-web"; username=$u; password=$u }).access_token }
```

Obtenir le code de réponse d'un appel :

```powershell
function Test-Api($method, $path, $user, $body) { $h=@{}; if ($user) { $h.Authorization="Bearer $(Get-Token $user)" }; $p=@{ Uri="http://localhost:8085$path"; Method=$method; Headers=$h; UseBasicParsing=$true }; if ($body) { $p.Body=$body; $p.ContentType="application/json" }; try { [int](Invoke-WebRequest @p).StatusCode } catch { [int]$_.Exception.Response.StatusCode } }
```

```powershell
$garde = '{"startDate":"2027-06-01","endDate":"2027-06-02"}'
```

| Commande | Résultat |
|---|---|
| `Test-Api GET /api/pharmacies` | 200 : lecture publique |
| `Test-Api POST /api/pharmacies/1/duties "" $garde` | 401 : pas de jeton |
| `Test-Api POST /api/pharmacies/1/duties patient $garde` | 403 : mauvais rôle |
| `Test-Api POST /api/pharmacies/2/duties pharmacien $garde` | 403 : pas sa pharmacie |
| `Test-Api POST /api/pharmacies/1/duties pharmacien $garde` | 201 : garde créée, à retirer ensuite dans le front |

Pour montrer le contenu d'un jeton (`iss`, `realm_access.roles`, `pharmacyId`), coller le résultat de `Get-Token pharmacien` dans
https://jwt.io : c'est un jeton de démonstration, valable cinq minutes.

**Jeton dans RabbitMQ.** Après l'ajout d'une garde, la trace `AUDIT ... by pharmacien` ([8. Dockerisation](08-dockerisation.md)) donne l'auteur lu
dans le jeton du message, une fois celui-ci validé. Pour voir le message lui-même, dans la console RabbitMQ, créer une file, la lier à l'exchange `pharmap.events` avec la clé
`pharmacy.#`, puis ajouter une garde depuis le front. *Get messages* montre l'en-tête `Authorization`.

## Consommer un événement avec son jeton

`DutyAuditListener`, dans `pharmacy-service`, montre le principe ; un autre service (`notification-service`) fera de même. Il valide le jeton reçu comme n'importe quel autre, avec le `JwtDecoder` que Spring
crée à partir de la même configuration :

```java
@RabbitListener(queues = "notification.duty")
void onDutyChanged(DutyChanged event, Message message) {
    // Pas de @Header String : au-delà de 1024 octets, RabbitMQ livre un LongString que Spring ne convertit pas
    String authorization = message.getMessageProperties().getHeaders().get("Authorization").toString();
    Jwt jwt = jwtDecoder.decode(authorization.substring("Bearer ".length())); // signature, expiration, iss
    ...
}
```

Un jeton dure cinq minutes. Un message resté plus longtemps en file arrive donc avec un jeton expiré : le consommateur doit prévoir ce
cas. Le jeton est aussi lisible par toute personne ayant accès à la console RabbitMQ.

## Sécuriser un autre microservice

1. Ajouter au `pom.xml` la dépendance `spring-boot-starter-security-oauth2-resource-server`.
2. Recopier le bloc `spring.security` de l'`application.yml` de `pharmacy-service`.
3. Recopier `SecurityConfig` et `KeycloakRolesConverter`, puis adapter les chemins et les rôles.
4. Pour les appels OpenFeign, ajouter un `RequestInterceptor` qui recopie l'en-tête `Authorization`. `pharmacy-service`
   n'en a pas : il n'appelle aucun autre service.
5. Dans le compose, ajouter `KEYCLOAK_JWK_SET_URI` et la dépendance `keycloak: { condition: service_healthy }`.
