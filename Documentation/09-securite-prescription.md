# 9. Sécurité Keycloak : `prescription-service` et Gateway

Même realm que `pharmacy-service` : `keycloak/pharmap-realm.json` vient de la branche de Manel Ouni, sans modification.

## Les étapes du devoir

| Étape demandée | Réalisation |
|---|---|
| Conteneur Keycloak et ordre de lancement | service `keycloak` du compose ; les microservices et la Gateway attendent `service_healthy` |
| Configurer le realm (script) | `keycloak/pharmap-realm.json`, importé par `--import-realm` au premier démarrage |
| `application.yml` + `pom.xml` | `spring-boot-starter-security-oauth2-resource-server` ; `issuer-uri` et `jwk-set-uri` |
| Classes de configuration | `security/SecurityConfig` (servlet) et `gateway/SecurityConfig` (réactif, WebFlux) |
| Rôles Keycloak vers rôles Spring | `KeycloakRolesConverter` : `realm_access.roles` `PATIENT` devient `ROLE_PATIENT` |
| Propager le jeton | appels OpenFeign : `FeignAuthConfig` ; messages RabbitMQ : `RabbitEventPublisher` et `MessageCaller` |
| Claim `iss` | `KC_HOSTNAME` dans le compose (voir plus bas) |
| Obtenir un jeton et tester | `scripts/tester.ps1` : 26 vérifications de bout en bout |

Comptes de démonstration : `patient` / `patient`, `pharmacien` / `pharmacien` (pharmacie 1), `admin` / `admin`.

## Droits

| Action | Sans jeton | PATIENT | PHARMACIST | ADMIN |
|---|---|---|---|---|
| Lire pharmacies et médicaments | 200 | 200 | 200 | 200 |
| Déposer une ordonnance, voir les siennes, la retirer | 401 | oui | 403 | 403 |
| Lire une ordonnance (détail, devis, génériques, disponibilité, couverture) | 401 | la sienne, sinon 403 | celles de sa pharmacie, sinon 403 | oui |
| Voir la file d'une pharmacie, valider, rejeter | 401 | 403 | sa pharmacie, sinon 403 | oui |
| Modifier le catalogue de médicaments | 401 | 403 | 403 | oui |
| Modifier un stock | 401 | 403 | oui | oui |

- **401** : on ne sait pas qui appelle. **403** : on le sait, mais il n'a pas le droit.
- La Gateway fait un premier contrôle, puis `prescription-service` revérifie tout (jeton, rôle, appartenance).
- Le patient est le claim `sub` du jeton. L'ancien en-tête `X-Patient-Id` envoyé par le client est **effacé** par la Gateway
  (`UserIdHeaderFilter`), qui le remplit à partir du jeton pour la répartition de charge par hachage.

## Le jeton suit l'utilisateur

```
Front --Bearer--> Gateway --Bearer--> prescription-service --Feign + Bearer--> pharmacy / drug-catalog / stock
                                              |
                                              +--message + en-tête Authorization--> RabbitMQ
```

**Feign et circuit breaker.** Resilience4j exécute l'appel dans un autre thread, alors que Spring Security garde l'utilisateur dans
le thread de la requête. `ResilienceConfig` utilise donc un `DelegatingSecurityContextExecutorService`, qui recopie l'utilisateur.
Sans lui, l'intercepteur Feign n'envoie aucun jeton (vérifié par `FeignTokenRelayTest`).

**RabbitMQ, à la réception** (`MessageCaller`) :

| Message reçu | Traitement |
|---|---|
| Jeton valide | traité au nom de cet utilisateur ; l'événement publié ensuite porte le même jeton |
| Jeton falsifié ou autre émetteur | ignoré, avec un avertissement dans les logs |
| Pas de jeton | accepté avec un avertissement : `reservation-service` ne le propage pas encore |

L'expiration n'est pas contrôlée pour les messages : un jeton dure 5 minutes, un message peut attendre plus longtemps.
Un jeton dépasse 1024 octets : le client RabbitMQ le livre en `LongString` et non en `String`, d'où le `toString()` du listener.

## Le claim `iss`

Un service refuse un jeton dont l'émetteur (`iss`) n'est pas exactement celui attendu. Or Keycloak s'appelle `localhost:8180` vu du
PC et `keycloak:8080` vu d'un conteneur.

- `KC_HOSTNAME: http://localhost:8180` : l'émetteur est toujours `http://localhost:8180/realms/pharmap`.
- `issuer-uri` : cette valeur, comparée au claim `iss`.
- `jwk-set-uri` : `http://keycloak:8080/...`, l'adresse interne où télécharger les clés publiques.

Le guide propose d'ajouter `keycloak` au fichier `hosts` de Windows ; avec ce réglage ce n'est pas nécessaire.

## Tester à la main

```powershell
$jeton = (Invoke-RestMethod "http://localhost:8180/realms/pharmap/protocol/openid-connect/token" -Method Post -Body @{ grant_type="password"; client_id="pharmap-web"; username="patient"; password="patient" }).access_token
Invoke-RestMethod "http://localhost:8080/api/prescriptions/me" -Headers @{ Authorization = "Bearer $jeton" }
```

Dans Postman : onglet *Authorization*, type *OAuth 2.0*, grant *Password Credentials*, client `pharmap-web` (sans secret).

## Limites connues

- `drug-catalog-service` et `stock-service` n'ont pas encore leur propre contrôle : leurs droits sont appliqués par la Gateway, et
  ils ne publient aucun port. Le contrôle « le pharmacien ne modifie que le stock de sa pharmacie » reste à faire dans `stock-service`.
- `reservation-service` appelle `GET /api/prescriptions/{id}/covers` : il doit maintenant propager le jeton (sinon 401).
- Le jeton est lisible par toute personne ayant accès à la console RabbitMQ.
