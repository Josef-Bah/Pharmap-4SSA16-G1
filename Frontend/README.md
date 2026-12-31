# Front-end Pharmap (Angular)

Application web des trois rôles (patient, pharmacien, administrateur). Elle consomme **uniquement** l'API Gateway (`http://localhost:8080`) et authentifie les utilisateurs via **Keycloak** (`http://localhost:8180`).

Projet créé en séance 4. Premiers écrans réalisés : ordonnances (espace patient et espace pharmacien),
branchés sur prescription-service à travers la gateway.

| Écran | Route | Appels (via la gateway) |
|---|---|---|
| Accueil | `/` | — |
| Espace patient | `/patient` | `GET /api/pharmacies`, `GET /api/drugs`, `POST /api/prescriptions`, `GET /api/prescriptions/me`, `GET /{id}/quote`, `/{id}/generics`, `/{id}/availability`, `DELETE /{id}` |
| Espace pharmacien | `/pharmacien` | `GET /api/prescriptions/pharmacy/{id}?status=`, `PATCH /{id}/validate`, `PATCH /{id}/reject` |

En développement, `proxy.conf.js` envoie `/api/**` à la gateway (`GATEWAY_URL`, par défaut `http://localhost:8080`) :
le front ne connaît aucun port de microservice. L'utilisateur se connecte sur la page Keycloak ; son jeton
est joint à chaque appel `/api` (`auth/auth.http.ts`) et le backend y lit son identité.

Tests : `npm test` (9 tests : composant racine, service API, jeton envoyé à la Gateway seulement, rôles).

## Lancer

```bash
cd pharmap-web
npm install
npm start          # http://localhost:4200  (GATEWAY_URL=http://localhost:8090 si la gateway n'est pas sur 8080)
```

## Écrans prévus

| Rôle | Écrans |
|---|---|
| Public | Recherche de médicaments, carte des pharmacies, pharmacies de garde |
| Patient | Réservations, ordonnances, alertes, notifications |
| Pharmacien | Gestion du stock, réservations à traiter, ordonnances à valider |
| Admin | Catalogue de médicaments, pharmacies |
