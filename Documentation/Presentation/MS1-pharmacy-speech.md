# MS1 · pharmacy-service : speech de 1 minute (Manel Ouni)

> À dire en ~1 min (≈ 145 mots). Slides à montrer pendant le speech : diagramme de classes (`Diagrams/ms1-pharmacy-classes.png`), puis interactions (`Diagrams/ms1-pharmacy-interactions.png`).

---

**[Rôle : 10 s]**
Je suis Manel Ouni, responsable de `pharmacy-service`. Il répond à deux questions du patient : quelles pharmacies sont près de moi, et lesquelles sont de garde ce soir ?

**[Conception : 15 s]** *(diagramme de classes)*
Une `Pharmacy` possède des horaires et des périodes de garde. Base MySQL dédiée : données relationnelles, intégrité, recherche par ville, date et zone.

**[API : 15 s]**
Douze endpoints REST. Les principaux : `GET /nearby` et `GET /on-duty`, publics ; `POST /api/pharmacies` renvoie 201, ou 409 si la licence existe déjà ; 404 si la pharmacie est inconnue.

**[Interactions : 20 s]** *(diagramme de séquence)*
Mon service n'appelle personne. En **synchrone**, Stock, Prescription et Réservation l'appellent avec OpenFeign pour vérifier qu'une pharmacie existe ; si je suis en panne, ils répondent 503. En **asynchrone**, quand une garde change, je publie `pharmacy.duty.changed` sur RabbitMQ : Notification le consomme, et le pharmacien n'attend pas.

**[Conclusion : 5 s]**
Le projet démarre, et ses 32 tests passent sans infrastructure.

---

## Questions probables du jury (réponses courtes)

| Question | Réponse |
|---|---|
| Pourquoi pharmacie et stock sont-ils deux services ? | Rythmes différents : une pharmacie change rarement, son stock change en permanence et exige une concurrence maîtrisée (`@Version`). Deux contextes bornés, deux bases. |
| Pourquoi MySQL ici ? | Relations 1-N avec intégrité référentielle, contrainte d'unicité de la licence, requêtes par ville / date / zone. Pas besoin de schéma flexible (réservé à MongoDB pour Notification). |
| Pourquoi synchrone pour « la pharmacie existe-t-elle » ? | L'appelant a besoin de la réponse immédiate pour accepter ou refuser sa propre requête. |
| Pourquoi asynchrone pour la garde ? | Personne n'attend le résultat : on découple, et si Notification est en panne les messages restent dans la file RabbitMQ. |
| Que se passe-t-il si MS1 est en panne ? | Les appelants ont un circuit breaker Resilience4j + fallback : 503 « réessayez », aucune écriture sans pharmacie vérifiée. |
| Et si RabbitMQ est en panne ? | La requête du pharmacien réussit : l'événement est publié **après le commit** et l'échec est journalisé. Limite assumée : pas de reprise. |
| Comment fonctionne « nearby » ? | Filtre SQL sur un rectangle autour du point, puis distance de Haversine en mémoire, tri par distance. Rayon par défaut 5 km, max 100 km. |
| Comment évitez-vous deux pharmacies avec la même licence ? | Vérification applicative (409) **et** contrainte unique en base (filet de sécurité contre les requêtes concurrentes). |
| Quel est le rôle de la Gateway / d'Eureka ? | La Gateway est l'entrée unique et route `/api/pharmacies/**` vers `lb://pharmacy-service` ; Eureka permet de trouver l'instance sans adresse en dur. |
| Que devient une pharmacie supprimée côté autres services ? | Pas de clé étrangère inter-bases : leurs `pharmacyId` restent orphelins ; limite connue, à traiter par événement ou suppression logique. |
