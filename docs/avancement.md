# Avancement PoolUp

Plan général du projet, étape par étape. **Ce fichier est la mémoire commune de l'équipe** : on le lit après chaque `git pull` pour savoir où on en est, et on le met à jour dans le même commit que le travail qu'il décrit.

Légende : `[x]` travail réalisé (les validations restantes sont précisées dans les notes), `[~]` en cours, `[ ]` à faire. La livraison complète au sens du CLAUDE.md exige aussi la réussite des tests locaux et de la CI.
Colonne « Qui » : prénom de la personne qui a pris l'étape, pour que deux personnes ne fassent pas la même chose.

## Où on en est

- **Plan de fin de projet** : `docs/plan-fin-projet.md` (version du 01/12 au soir) donne la répartition, l'ordre et les tickets Jira de chacun. Défense le vendredi 04/12/2026, gel du code le jeudi 03/12 à 20h
- **Exigences du prof** : (1) API exposée en OpenAPI : faite (0.6, SCRUM-17) ; spec exportée dans `openapi/openapi.json` : faite (0.7, SCRUM-69). (2) Client TypeScript généré depuis cette spec : génération et intégration auth faites (0.8 et 0.9, Hela). (3) Back et front synchronisés à la compilation et en CI : contrôle de la spec et enchaînement back → front en place (0.10, Hela)
- **Front passager et conducteur (01/12/2026, Hela)** : recherche, carte, fiche trajet, réservations, tableau de bord conducteur et formulaire trajet (4.3 et 4.4)
- **Dernières étapes réalisées (01/12/2026, Nazim)** : 0.6 Swagger (28 opérations documentées), 0.7 export de la spec, 5.1 Docker Compose complet (`docker compose up -d --build`, http://localhost:8000). 95 tests back et 21 tests front verts en local
- **Ce soir (mardi 01/12)** :
  - Hela : 0.8 (SCRUM-70) client généré, 0.9 (SCRUM-71) remplacement des appels écrits à la main, 0.10 (SCRUM-72) CI, puis 4.3 (SCRUM-35) passager et 4.4 (SCRUM-36) conducteur
  - Baptiste : 3.8 (SCRUM-31) WebSocket sécurisé, 3.9 (SCRUM-73) tests des règles 5 et 7, puis 4.5 (SCRUM-37) messages et 4.6 (SCRUM-38) notes ; bonus 3.10 (SCRUM-74)
  - Nazim : 5.3 (SCRUM-75) docs, relecture et déblocage de Hela et Baptiste
- **Demain (mercredi 02/12), Etienne** : 3.11 (SCRUM-32) points ouverts admin, 4.7 (SCRUM-39) écrans admin, 5.2 (SCRUM-41) scénario de démo
- **SCRUM-31 (3.8) et SCRUM-73 (3.9)** : WebSocket sécurisé par JWT et contrôles d’accès à la discussion. Tests REST des règles 5 (discussion privée) et 7 (notes après un trajet terminé).
- **SCRUM-37 (4.5)** : discussions accessibles depuis le bandeau, historique chargé via le client Angular généré, abonnement et envoi en direct par STOMP.
- **À trancher (admin, 3.11)** : masquer un trajet (aucun champ prévu, l'écran admin « Trajets » est en lecture seule), note interne sur un signalement (pas de colonne `admin_note`), signaler une note abusive (`RATING`), et que faire des trajets / réservations à venir d'un compte suspendu (rien n'est annulé automatiquement aujourd'hui)
- **Points bloquants** : aucun. Sans Java 21 installé, les tests se lancent dans un conteneur (voir « Lancer les tests sans Java 21 » plus bas)

## Phase 0 : socle technique

| #   | Étape | État | Qui | Notes |
|-----|-------|------|-----|-------|
| 0.1 | Squelette Spring Boot 3.5.16 (Maven wrapper, Lombok, package `fr.esilv.poolup`) | [x] | Nazim | Compile. Initializr ne propose plus Boot 3 : `pom.xml` écrit à la main |
| 0.2 | `application.properties` (connexion base, Flyway, `ddl-auto=validate`, UTC) | [x] | Nazim | Démarrage local validé le 02/10/2026 (`docker compose up -d` puis `.\mvnw.cmd spring-boot:run`, HTTP 401 attendu). Flyway applique les migrations au démarrage ; CI verte. `ddl-auto=validate` vérifiera les entités dès qu'il y en aura |
| 0.3 | Test d'intégration de base avec Testcontainers (le contexte démarre sur un vrai PostgreSQL) | [x] | Hela | Configuration Testcontainers 1.x avec `postgres:16` et `@ServiceConnection`. Tests : contexte + migrations Flyway + 7 tables, villes chargées, contraintes via le script SQL existant. CI verte |
| 0.4 | CI GitHub Actions : `./mvnw verify` à chaque push | [x] | Hela | Workflow `backend-ci.yml` sur chaque push et pull request : Java 21 Temurin, cache Maven, Docker du runner Ubuntu, `./mvnw --batch-mode --no-transfer-progress verify`, rapports de tests conservés. Wrapper rendu exécutable. Exécutions GitHub Actions réussies sur `main` |
| 0.5 | Module `common` : format d'erreur unique + `@RestControllerAdvice` (400/401/403/404/409) | [x] | Nazim | Format standard `ProblemDetail` (RFC 9457) : `status`, `title`, `detail`, `instance`, plus `errors` (champ -> message) pour un 400. Dans les services : `throw ApiException.conflict("...")` (aussi `badRequest`, `unauthorized`, `forbidden`, `notFound`). Contrainte de base violée -> 409 (filet de sécurité), erreur imprévue -> 500 sans détail. Les 401/403 levés par les filtres de sécurité seront formatés dans le `SecurityConfig` (2.1). Test `GlobalExceptionHandlerTests` (6 cas, sans Docker) |
| 0.6 | Swagger / springdoc | [x] | Nazim | SCRUM-17. springdoc-openapi 2.10.1 (branche 2.x pour Spring Boot 3 ; la 3.x vise Spring Boot 4). `common/OpenApiConfig` : titre, description, schéma `bearerAuth` (JWT) appliqué à toutes les routes ; seules `register` et `login` en sont retirées (`@SecurityRequirements` vide). `/api/cities` reste protégée, comme dans `SecurityConfig`. Chaque contrôleur a `@Tag`, chaque endpoint `@Operation` (résumé en français, `operationId` stable utilisé par le client généré) et `@ApiResponse` pour les codes réellement renvoyés ; erreurs en `application/problem+json` avec le schéma `ProblemDetail` ; 403 « rôle ADMIN requis » sur tout `/api/admin/**`. Le paramètre `@AuthenticationPrincipal Jwt` est ignoré par springdoc. `springdoc.default-produces-media-type=application/json` (sinon `*/*`). Records imbriqués de `AdminReportResponse` nommés `AdminReportPerson` / `AdminReportTarget` dans la spec (JSON inchangé). Test `OpenApiDocsIntegrationTests` (8 tests) : 23 chemins, 28 opérations et leurs `operationId`, `register`/`login` seules publiques, aucun paramètre `jwt`, erreurs 4xx en `ProblemDetail`, 401 sur toute route protégée, 403 sur l'admin, Swagger UI servie. **Pour ajouter un endpoint** : l'annoter de la même façon et l'ajouter à la liste du test |
| 0.7 | Export de la spec dans `openapi/openapi.json` | [x] | Nazim | SCRUM-69. Le test `OpenApiSpecExportTests` lit `/v3/api-docs` et réécrit `openapi/openapi.json` (racine du dépôt) à chaque `./mvnw verify`, sans démarrer de serveur. Sortie stable : clés triées par ordre alphabétique, indentation de 2 espaces, fins de ligne LF (imposées aussi par `openapi/.gitattributes`), serveur relatif `/` (déclaré dans `OpenApiConfig`, sinon l'URL dépendrait du port). Vérifié : deux `verify` de suite, `git status` propre. **Fichier versionné, ne jamais le modifier à la main** : après un changement d'API, lancer `./mvnw verify` et commiter `openapi/openapi.json` avec le code. Le front génère son client depuis ce fichier |
| 0.8 | Client TypeScript généré depuis `openapi/openapi.json`, lancé avant le build et les tests du front | [x] | Hela | SCRUM-70. ng-openapi-gen génère les DTO et services Angular dans `frontend/src/app/api`. Build et 21 tests verts en local. Une mutation du type de `RegisterRequest.firstName` dans une copie de la spec entraîne TS2322 à la compilation |
| 0.9 | Remplacer les appels écrits à la main (`auth.service.ts`) par le client généré | [x] | Hela | SCRUM-71. Authentification via le service généré, JWT vérifié sur les requêtes générées. Build et 21 tests verts en local |
| 0.10 | CI : contrôle de la spec exportée, puis génération, build et tests du front | [x] | Hela | SCRUM-72. Après Maven, `git diff --exit-code openapi/openapi.json` bloque le job front si la spec a changé. Vérifié localement : 95 tests back verts sur main et diff vide. Dans une copie temporaire, la limite de `RegisterRequest.firstName` est passée de 100 à 99, les tests back sont restés verts et le diff a renvoyé 1. Build front et 21 tests verts |

## Phase 1 : schéma de base (Flyway)

| #   | Étape | État | Qui | Notes |
|-----|-------|------|-----|-------|
| 1.1 | `V1__schema.sql` : les 7 tables et toutes les contraintes du CLAUDE.md | [x] | Baptiste | Migration V1 appliquée sur PostgreSQL 16. Script SQL : 25 refus attendus et cas valides vérifiés, rejoué automatiquement par `PoolupApplicationTests` ; CI verte |
| 1.2 | `V2__cities.sql` : liste des villes avec coordonnées | [x] | Etienne | 48 villes (grandes villes françaises + Île-de-France, dont « La Défense » comme dans les maquettes). Ajoute la contrainte `uq_cities_name` (nom unique, sinon la liste déroulante serait ambiguë). Test `citiesAreLoadedByFlyway` + contrôle d'unicité dans `schema_assertions.sql`. `mvnw verify` réussi en local |
| 1.3 | Jeu de données de démo, séparé des scripts de schéma | [x] | Etienne | `db/demo/R__demo_data.sql`, chargé seulement avec le profil `demo` (voir ci-dessous). Personnages et trajets des maquettes, dates relatives au jour du chargement. Test `DemoDataTests` : cohérence avec les règles 1, 2, 5, 6, 7, mot de passe BCrypt, rechargement sans doublon. **Si le schéma évolue (nouvelle colonne obligatoire…), mettre ce script à jour dans le même commit** |

### Vérification du schéma (1.1)

Le script `backend/src/test/resources/db/schema_assertions.sql` vérifie les contraintes de places, prix, statuts, coordonnées, unicité des emails, réservations confirmées et notes, ainsi que le refus de se noter soi-même. Il vérifie aussi qu'une réservation annulée permet une nouvelle réservation confirmée. Les données de test sont annulées par `ROLLBACK` ; lancer sur une base de développement.

Après le démarrage du backend (qui applique Flyway), depuis la racine du dépôt, sous PowerShell :

```powershell
Get-Content -Raw -Encoding UTF8 backend/src/test/resources/db/schema_assertions.sql | docker compose exec -T db psql -U poolup -d poolup -v ON_ERROR_STOP=1
```

Cette vérification SQL est aussi exécutée automatiquement par `PoolupApplicationTests.schemaConstraintsRejectInvalidData` lors de `cd backend && ./mvnw verify`, sur un conteneur PostgreSQL 16 isolé. Java 21 et Docker doivent être disponibles ; aucun démarrage préalable de Docker Compose n'est nécessaire. Les contrôles métier entre plusieurs tables (participants, droits, trajet terminé) restent à implémenter dans les services. `reports.target_id` n'a pas de clé étrangère car la table cible dépend de `target_type` ; le service admin devra vérifier la cible.

### Données de démo (1.3)

```bash
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

- Comptes : `admin@demo.poolup.fr` (ADMIN), `karim@`, `ines@`, `hugo@`, `sofia@`, `camille@` (conducteurs), `lea@`, `theo@`, `paul@`, `max@` (passagers), `nina@` (suspendue), tous en `@demo.poolup.fr`, mot de passe `demo1234`.
- Le script est une migration Flyway **répétable** (`R__`) : elle passe après les scripts de schéma et est rejouée à chaque modification du fichier. Elle supprime d'abord les anciens comptes `@demo.poolup.fr` et tout ce qui leur est lié, puis recrée les données ; le reste de la base n'est pas touché.
- Les dates sont calculées au moment du chargement : pour « rafraîchir » la démo (trajets à venir redevenus passés), modifier le script ou repartir d'une base vide (`docker compose down -v`, qui efface **toute** la base locale).
- `application.properties` contient `spring.flyway.ignore-migration-patterns=*:future,repeatable:missing` pour que l'application démarre aussi sans le profil `demo` sur une base où la démo a été chargée.

### Lancer les tests sans Java 21

Docker Desktop doit tourner. Depuis `backend/`, en Git Bash : le JDK 21 est fourni par un conteneur, Testcontainers utilise le Docker de la machine.

```bash
MSYS_NO_PATHCONV=1 docker run --rm -v //var/run/docker.sock:/var/run/docker.sock -v "$(pwd -W):/app" -v poolup-m2:/root/.m2 -w /app -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal eclipse-temurin:21-jdk sh ./mvnw -B -ntp verify
```

## Phase 2 : comptes

| #   | Étape | État | Qui | Notes |
|-----|-------|------|-----|-------|
| 2.1 | `auth` : inscription, connexion, JWT, BCrypt, `SecurityConfig`, compte `SUSPENDED` refusé | [x] | Nazim | `POST /api/auth/register` (201, 409 si email pris), `POST /api/auth/login` (401 identifiants faux, 403 compte suspendu), `GET /api/auth/me`. JWT HS256 via Spring OAuth2 Resource Server, valable 24 h. Entité `User`, `UserRepository`, `UserResponse` créés dans `users` (à réutiliser en 2.2). Test `AuthIntegrationTests` (9 cas) |
| 2.2 | `users` : consulter / modifier son profil et sa voiture | [x] | Nazim | `GET /api/users/me` et `PUT /api/users/me` ajoutés, validation de `firstName` / `lastName` / `carModel`, mise à jour de la voiture et tests d'intégration `UserProfileIntegrationTests` passés |
| 2.3 | `cities` : endpoint de liste des villes | [x] | Hela | `GET /api/cities` (JWT requis) renvoie les villes Flyway triées par nom : `id`, `name`, `latitude`, `longitude`. Couches JPA / service en lecture seule / contrôleur, réponse DTO. `CityIntegrationTests` : contenu complet et tri, 401 sans jeton, 401 avec jeton invalide. **Tests validés le 02/10/2026** (Etienne) : `mvnw verify` local, 32 tests verts. Visibilité Swagger à vérifier après 0.6 |

### Utiliser l'authentification (2.1)

- Le front envoie le jeton reçu au login dans l'en-tête `Authorization: Bearer <token>`. Toutes les routes demandent un jeton sauf `POST /api/auth/register`, `POST /api/auth/login` et Swagger ; `/api/admin/**` demande le rôle `ADMIN`.
- Dans un contrôleur, l'utilisateur connecté : `@AuthenticationPrincipal Jwt jwt`, puis `Long.valueOf(jwt.getSubject())` (le sujet du jeton est l'id de l'utilisateur). Le jeton contient aussi `email` et `role`.
- Erreurs métier dans un service : `throw ApiException.conflict("...")` (ou `badRequest`, `unauthorized`, `forbidden`, `notFound`), format commun de 0.5.
- Tests d'intégration hors du package racine : `@Import(TestcontainersConfiguration.class)` (classe rendue `public`) ; exemple complet dans `AuthIntegrationTests` (vrais jetons, MockMvc).
- Clé de signature : `poolup.jwt.secret` (variable `JWT_SECRET`, au moins 32 caractères ; la valeur par défaut ne sert qu'en développement). Durée : `JWT_EXPIRATION` (24 h par défaut).
- Limite connue : un jeton déjà émis reste valable jusqu'à son expiration, même si le compte est suspendu entre-temps (à traiter si besoin en 3.7). Front local : proxy Angular `/api/**` vers `localhost:8080` (4.1), donc pas de CORS nécessaire. Prévoir le relais `/api/` en production (5.1).
- Comptes de démo (profil `demo`) : connexion avec `prenom@demo.poolup.fr` / `demo1234`.

## Phase 3 : modules métier (parallélisables une fois la phase 2 faite)

| #   | Étape | État | Qui | Notes |
|-----|-------|------|-----|-------|
| 3.1 | `trips` : publier (validation), chercher, modifier (règle 3), annuler (règle 6) | [x] | Etienne | `POST /api/trips` (201), `GET /api/trips?departureCityId=&arrivalCityId=&date=AAAA-MM-JJ&seats=` (filtres facultatifs, jour en heure de Paris, trajets OPEN/FULL pas encore partis, triés par heure de départ ; FULL inclus sauf si `seats` est donné), `GET /api/trips/{id}`, `GET /api/trips/mine` (tableau de bord conducteur, tous statuts), `PUT /api/trips/{id}` (même corps que la publication), `POST /api/trips/{id}/cancel`. Réponse `TripResponse` : villes avec coordonnées, `seatsBooked`, conducteur réduit à prénom + initiale du nom + voiture (pas d'email). 400 : date passée, villes identiques ou inconnues, places hors 1..8, prix <= 0 ; 403 : pas le conducteur ; 404 ; 409 : places déjà réservées (règle 3), trajet annulé, terminé ou déjà parti. Modifier/annuler verrouille la ligne du trajet (`SELECT ... FOR UPDATE`) : une réservation simultanée attend, aucun décompte écrasé. Annuler passe les réservations `CONFIRMED` en `CANCELLED` (+ `cancelled_at`) dans la même transaction (requête dans `TripRepository`, en attendant le module `bookings`). `TripIntegrationTests` : 19 tests verts en local |
| 3.2 | `trips` : tâche `@Scheduled` qui passe les trajets partis à `COMPLETED` | [x] | Etienne | `TripCompletionJob`, chaque nuit à 3 h heure de Paris (`poolup.trips.completion-cron`, surchargeable par `TRIPS_COMPLETION_CRON`) : une seule requête `UPDATE` passe les trajets OPEN/FULL dont l'heure de départ est passée à `COMPLETED` (ouvre les notes, règle 7). Planification activée par `common/SchedulingConfig`. Entre le départ et le passage de la tâche, un trajet ne peut déjà plus être modifié ni annulé (heure vérifiée) et n'apparaît plus dans la recherche ; **3.3 doit aussi vérifier `departure_at > now()` dans la requête de réservation**. `TripCompletionJobTests` : OPEN/FULL partis -> COMPLETED, annulés et à venir intacts, tâche rejouable, cron enregistré. 3 tests verts en local |
| 3.3 | `bookings` : réserver en une requête atomique (règles 1 et 2), annuler (FULL -> OPEN) | [x] | Nazim | `POST /api/trips/{tripId}/bookings` `{"seats": n}` (201), `GET /api/bookings/mine` (historique passager, réservations annulées comprises, avec le trajet et son statut : règle 6 visible), `POST /api/bookings/{id}/cancel`. Réservation : une seule requête `UPDATE trips ... WHERE status = 'OPEN' AND seats_available >= n AND departure_at > now() AND driver_id <> passager` (0 ligne = 409), passage à `FULL` dans la même requête, puis création de la réservation dans la même transaction. 403 : son propre trajet ; 409 : complet, pas assez de places, annulé, terminé, déjà parti, déjà réservé (aussi garanti par l'index unique, l'échec annule le décompte) ; 400 : places hors 1..8 ; 404. Annulation par le passager seulement (403 sinon), avant le départ, une seule fois (409) : places rendues, `FULL -> OPEN`. Verrouille le trajet avant la réservation, dans le même ordre que l'annulation du trajet par le conducteur (pas d'interblocage). `BookingIntegrationTests` : 11 tests |
| 3.4 | `bookings` : test de concurrence (1 place, 2 réservations parallèles : 201 + 409) | [x] | Nazim | Test clé pour le jury. `BookingConcurrencyTests` : vrai serveur HTTP, requêtes lancées au même instant depuis plusieurs threads, état final vérifié en base. (1) 1 place, 2 passagers : 201 + 409, trajet `FULL`, rejoué 10 fois ; (2) 3 places, 10 passagers : exactement 3 × 201 et 7 × 409 ; (3) double clic du même passager : 1 réservation, places décomptées une seule fois (rejoué 10 fois). Contre-vérifié : avec une version « lire puis écrire » du décompte, le test échoue (deux 201) |
| 3.5 | `chat` : messages REST + WebSocket STOMP, accès réservé (règle 5, aussi sur le WebSocket) | [x] | Baptiste | `GET/POST /api/trips/{tripId}/messages` (JWT requis), accès réservé au conducteur et aux passagers confirmés. WebSocket sécurisé en 3.8 et droits REST vérifiés en 3.9. |
| 3.6 | `ratings` : noter après un trajet terminé (règle 7), moyenne calculée à la lecture | [x] | Baptiste | `POST /api/trips/{tripId}/ratings`, `GET /api/trips/{tripId}/ratings` et `GET /api/users/{userId}/ratings`. Les notes sont réservées au conducteur et aux passagers confirmés d’un trajet terminé, avec une seule note par personne et par trajet. Règle vérifiée en 3.9. |
| 3.7 | `admin` : signalements, sanctions (suspendre un compte), routes `/api/admin/**` | [x] | Etienne | **Utilisateurs** : `POST /api/reports` `{targetType: TRIP|USER|MESSAGE, targetId, reason}` (201). Cible vérifiée (404 si absente) ; un message ne peut être signalé que par un participant de la discussion (règle 5, 404 sinon, rien ne fuit) ; pas soi-même ni son propre message (400) ; même signalement encore ouvert (409). **Admin** (rôle ADMIN, 403 sinon) : `GET /api/admin/reports?status=OPEN|RESOLVED` (avec auteur, texte du message, trajet, personne visée), `POST /api/admin/reports/{id}/resolve` (409 si déjà traité), `GET /api/admin/users?query=` (recherche email / nom, `%` pris littéralement), `POST /api/admin/users/{id}/suspend` et `/reactivate` (un ADMIN ne peut pas être suspendu : 409), `DELETE /api/admin/messages/{id}` (204), `GET /api/admin/trips` (tous statuts). Traiter un signalement = l'action (supprimer le message, suspendre) puis `resolve` ; « Classer sans suite » = `resolve` seul. **Suspension immédiate** : le décodeur JWT (`SecurityConfig`) vérifie aussi que le compte est `ACTIVE` ; un jeton émis avant la suspension est refusé (401) dès la requête suivante (une lecture de `users` par clé primaire par requête). `MessageService.canAccessTripChat` rendu public pour les signalements. `AuthIntegrationTests` : la route admin répond maintenant 200 (et plus 404). `AdminIntegrationTests` : 12 tests verts en local |
| 3.8 | Sécuriser le WebSocket (règle 5) | [x] | Baptiste | SCRUM-31. Poignée de main publique sur `/ws` (WebSocket natif et transports SockJS), JWT dans l’en-tête STOMP `Authorization: Bearer …` au `CONNECT`. Seuls le conducteur et les passagers confirmés peuvent s’abonner à `/topic/trips/{tripId}` ou envoyer vers `/app/chat/{tripId}`. `ChatWebSocketIntegrationTests` couvre les refus et la réception en direct (6 tests). |
| 3.9 | Tests des règles 5 (REST : refus d'un non-participant + succès) et 7 (4 refus + succès) | [x] | Baptiste | SCRUM-73. `ChatIntegrationTests` vérifie les droits de lecture et d’écriture. `RatingIntegrationTests` vérifie les refus, la note dans les deux sens et la moyenne. |
| 3.10 | Tests unitaires des services + couverture JaCoCo | [ ] | Baptiste | SCRUM-74 (bonus) |
| 3.11 | Trancher les points ouverts admin (masquer un trajet, note interne, signaler une note, compte suspendu) | [ ] | Etienne | SCRUM-32, mercredi 02/12 (15 minutes avec l'équipe) |

## Phase 4 : front Angular

| #   | Étape | État | Qui | Notes |
|-----|-------|------|-----|-------|
| 4.1 | Squelette Angular, intercepteur JWT, guards (connecté, admin) | [x] | Hela | Angular 21.2 standalone, TypeScript strict, routes chargées à la demande. JWT en `sessionStorage`, envoyé uniquement vers `/api/` hors login/register ; 401 privé -> déconnexion. Guards revérifiant `/api/auth/me`, rôle ADMIN issu du serveur. Proxy local vers le backend (pas de CORS nécessaire). Build production vert, tests Vitest/jsdom verts ; workflow `frontend-ci.yml` ajouté, CI après push à confirmer |
| 4.2 | Connexion / inscription, choix du mode passager / conducteur | [x] | Hela | `/login`, `/register` : formulaires validés, erreurs 400/401/403/409 et réseau, protection contre la double soumission. Mode choisi à la connexion/inscription, mémorisé en `localStorage`, modifiable dans le bandeau ; déconnexion ; ADMIN dirigé vers `/admin`. Interface adaptée des maquettes sous le nom PoolUp. `/passenger`, `/driver`, `/admin` sont des pages d'accueil à compléter en 4.3/4.4/4.7. 21 tests front verts au total ; CI après push à confirmer. Commandes dans `frontend/README.md` |
| 4.3 | Passager : recherche + carte Leaflet, détail du trajet, mes réservations | [x] | Hela | SCRUM-35. Recherche par villes et date, carte OpenStreetMap, détail avec la note du conducteur, réservation et actualisation des places en cas de 409. Historique classé et annulation. Tous les appels REST passent par le client généré. Build et 24 tests verts, dont un par écran |
| 4.4 | Conducteur : tableau de bord, publier / modifier / annuler un trajet | [x] | Hela | SCRUM-36. Tableau de bord par statut, formulaire validé avec aperçu cartographique, erreurs métier affichées et annulation confirmée. Bouton de notation visible sur les trajets terminés, à brancher par Baptiste. Build et 27 tests verts en local |
| 4.5 | Messages (client STOMP) | [x] | Baptiste | SCRUM-37. `/messages` liste les trajets conduits et les réservations confirmées. `/messages/:tripId` vérifie l’accès via l’historique REST, puis ouvre STOMP sur `/ws` avec le JWT. Tests Angular de la liste des discussions, de l’historique et du direct, et du refus d’accès. |
| 4.6 | Notes (formulaires passager et conducteur, moyenne affichée) | [~] | Baptiste | SCRUM-38. `GET /api/trips/{tripId}/rating-candidates` donne au conducteur d’un trajet terminé les passagers confirmés qu’il peut encore noter. Route documentée et testée. |
| 4.7 | Admin : signalements, utilisateurs, trajets | [ ] | Etienne | SCRUM-39, mercredi 02/12, après 3.11 |

## Phase 5 : livraison

| #   | Étape | État | Qui | Notes |
|-----|-------|------|-----|-------|
| 5.1 | Docker Compose complet (front + back + base en une commande) | [x] | Nazim | SCRUM-40. `docker compose up -d --build` puis http://localhost:8000 (`POOLUP_PORT`). `backend/Dockerfile` : build avec le wrapper Maven (tests sautés, ils tournent en CI), exécution sur `eclipse-temurin:21-jre-alpine`, utilisateur non root. `frontend/Dockerfile` : contexte = racine du dépôt (accès à `openapi/openapi.json` pour la génération du client en prebuild, voir `.dockerignore`), build Angular puis nginx (`frontend/nginx.conf`) qui sert le front, renvoie les routes Angular vers `index.html` et relaie `/api/`, `/ws` (en-têtes `Upgrade` / `Connection` pour le WebSocket) et Swagger vers le back, non exposé. Ordre garanti par les healthchecks : base prête, puis back prêt (`/v3/api-docs`), puis front. Back en profil `demo`. Réglages dans `.env` (modèle versionné `.env.example`, `.env` ignoré) : `POSTGRES_*`, `JWT_SECRET` (transmis seulement s'il est défini, sinon clé de développement), `POOLUP_PORT`. `docker compose up -d db` fonctionne toujours seul. Vérifié le 01/12/2026 : 3 conteneurs `healthy`/démarrés, page 200, `/api/cities` 401 sans jeton, `/v3/api-docs` 200, login démo OK, montée WebSocket `/ws/websocket` 101 à travers nginx |
| 5.2 | Données de démo chargées, scénario de démo répété | [ ] | Etienne | SCRUM-41, mercredi 02/12. Répétition à 4 le jeudi 03/12 sur une installation propre (`git clone` puis `docker compose up -d --build`) |
| 5.3 | Documentation à jour (`docs/`, README, points ouverts tranchés) | [~] | Nazim | SCRUM-75 : `avancement.md` aligné sur le plan du 01/12 au soir ; README : section « Lancer le projet » complétée avec 5.1. Reste : rôles de l'équipe dans le README, points ouverts tranchés |
