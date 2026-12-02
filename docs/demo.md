# Scénario de démo : défense du vendredi 4 décembre 2026

Déroulé en 10 minutes environ. Pour chaque étape : le compte, quoi cliquer, ce qu'on doit voir, et une phrase pour le jury.

Tous les comptes de démo ont le mot de passe **`demo1234`** (voir le README). Les dates des trajets sont calculées au chargement des données : « demain » veut dire le lendemain du `docker compose up`.

## Avant la démo (5 minutes avant)

1. Repartir d'une base propre, pour que les trajets « à venir » soient bien à venir :
   ```bash
   docker compose down -v
   docker compose up -d --build
   docker compose ps          # db et backend « healthy », frontend démarré
   ```
2. Ouvrir deux fenêtres côte à côte : une fenêtre normale et une **fenêtre de navigation privée**. La session est gardée par onglet, mais une fenêtre privée évite toute confusion entre deux comptes.
3. Garder ouverts dans des onglets : http://localhost:8000/swagger-ui/index.html, le fichier `openapi/openapi.json`, `.github/workflows/backend-ci.yml`, et le rapport JaCoCo `backend/target/site/jacoco/index.html` (produit par un `./mvnw verify` lancé avant la défense).

| # | Étape | Durée |
|---|---|---|
| 1 | Lancement en une commande | 0:30 |
| 2 | Parcours passager | 1:30 |
| 3 | Parcours conducteur | 1:30 |
| 4 | Discussion en direct | 1:30 |
| 5 | Notation | 1:00 |
| 6 | Administration | 1:30 |
| 7 | Ingénierie | 2:30 |

---

## 1. Lancement en une commande

- **Faire** : montrer le terminal avec `docker compose up -d --build`, puis `docker compose ps`. Ouvrir http://localhost:8000.
- **On voit** : trois conteneurs (`db`, `backend`, `frontend`), puis la page de connexion PoolUp.
- **À dire** : « Toute l'application démarre en une commande : la base PostgreSQL, le back Spring Boot et le front Angular servi par nginx, dans le bon ordre grâce aux healthchecks, avec les données de démo. »

## 2. Parcours passager

**Compte** : `max@demo.poolup.fr`, mode **Passager**.

1. Se connecter avec « Se connecter comme passager ».
2. Recherche : départ **La Défense**, arrivée **Lille**, date de **demain**, puis « Rechercher ».
   - **On voit** : le trajet de Nazim (8 h 15, 2 places restantes) et celui de Sofia (18 h 45, complet), et leurs points de départ sur la carte OpenStreetMap.
3. Ouvrir le trajet de **Nazim, 8 h 15**.
   - **On voit** : le détail (point de rendez-vous, voiture, prix, places restantes : 2 sur 3) et la note moyenne de Nazim.
4. Réserver **1 place** avec « Réserver ».
   - **On voit** : la réservation confirmée, puis « Voir mes réservations ».
5. Ouvrir « Mes réservations ».
   - **On voit** : le trajet La Défense → Lille, statut confirmé, avec le bouton d'annulation.
- **À dire** : « Le passager cherche, voit les trajets sur la carte et réserve. Côté serveur, la réservation est une seule requête SQL qui vérifie et décrémente les places en même temps : c'est ce qui garantit qu'une place n'est jamais vendue deux fois. »

## 3. Parcours conducteur

**Compte** : `nazim@demo.poolup.fr`, mode **Conducteur** (dans l'autre fenêtre).

1. Se connecter avec « Se connecter comme conducteur ».
   - **On voit** : le tableau de bord « Mes trajets », classé en À venir, Passés, Annulés, avec les places restantes de chaque trajet. La Défense → Lille affiche maintenant **1 place restante sur 3** (Hela et Max).
2. « Publier un trajet » : Paris → Lille, point de rendez-vous « Gare du Nord », une date à venir, 3 places, 15 €, puis publier.
   - **On voit** : le nouveau trajet dans « À venir ».
3. Sur **La Défense → Lille**, cliquer « Modifier » et passer le nombre de places de **3 à 1**, puis enregistrer.
   - **On voit** : le refus du serveur, affiché dans le formulaire : 2 places sont déjà réservées.
- **À dire** : « Le conducteur ne peut pas retirer des places déjà prises. Le front affiche l'erreur, mais c'est le serveur qui décide : il répond 409, même si on appelait l'API directement. »

## 4. Discussion en direct

**Comptes** : `nazim@demo.poolup.fr` (fenêtre 1) et `hela@demo.poolup.fr` (fenêtre 2, en mode Passager).

1. Les deux ouvrent « Messages » dans le bandeau, puis la discussion **La Défense → Lille**.
   - **On voit** : l'historique (Hela : « Bonjour ! Je serai au point de rendez-vous… », réponse de Nazim).
2. Hela écrit « J'arrive dans 5 minutes » et l'envoie.
   - **On voit** : le message apparaît **tout de suite** dans la fenêtre de Nazim, sans recharger.
3. Copier l'adresse de la discussion (fenêtre de Nazim). Dans la fenêtre 2, se déconnecter, se connecter avec `paul@demo.poolup.fr`, puis coller l'adresse.
   - **On voit** : « Cette discussion est réservée au conducteur et aux passagers confirmés. »
- **À dire** : « La discussion passe par un WebSocket STOMP. Les droits sont vérifiés côté serveur : le jeton à la connexion, puis l'appartenance au trajet à chaque abonnement et à chaque envoi, pas seulement en REST. »

## 5. Notation après un trajet terminé

**Compte** : `nazim@demo.poolup.fr`, mode Conducteur.

1. Tableau de bord, section **Passés** : trajet terminé **Paris → Reims**, cliquer « Noter les passagers ».
   - **On voit** : seul **Baptiste** est proposé (Hela est déjà notée).
2. Choisir Baptiste, note **5**, commentaire « Passager ponctuel », enregistrer.
   - **On voit** : « Note enregistrée. », et Baptiste n'est plus proposé.
3. Se connecter avec `baptiste@demo.poolup.fr` et ouvrir son profil (son prénom dans le bandeau).
   - **On voit** : « Note moyenne · 5 / 5 (2 avis) » (la note de Paul sur La Défense → Amiens, plus celle de Nazim).
- **À dire** : « On ne note que les personnes avec qui on a vraiment voyagé, une fois le trajet terminé et une seule fois. La moyenne est calculée à la lecture, jamais stockée, donc elle ne peut pas se désynchroniser. »

## 6. Administration

**Compte** : `admin@demo.poolup.fr` (le lien « Administration » du bandeau n'apparaît que pour un administrateur).

1. Onglet **Signalements**, filtre « À traiter ».
   - **On voit** : trois signalements. Celui de Hela sur un **message** de Paul : « Publicité sans rapport avec le trajet », avec le texte du message.
2. Sur ce signalement : « Supprimer le message », puis « Confirmer la suppression ».
   - **On voit** : « Message supprimé. » sur la carte.
3. Cliquer « Résoudre ».
   - **On voit** : le signalement disparaît de la liste « À traiter » ; il est dans le filtre « Résolus ».
4. Onglet **Utilisateurs** : chercher « max », puis « Suspendre » et « Confirmer la suspension ».
   - **On voit** : le statut passe à « Suspendu ».
5. Dans la fenêtre privée, tenter de se connecter avec `max@demo.poolup.fr`.
   - **On voit** : la connexion est refusée (compte suspendu).
6. (Si on a le temps) onglet **Trajets** : tous les trajets, tous statuts, en lecture seule.
- **À dire** : « L'administrateur traite les signalements, supprime un message et suspend un compte. La suspension est immédiate : même un jeton déjà émis est refusé dès la requête suivante. Toutes les routes `/api/admin` sont réservées au rôle ADMIN côté serveur. »

## 7. Ingénierie

1. **Swagger** : http://localhost:8000/swagger-ui/index.html.
   - **On voit** : toutes les routes, groupées par module, avec les codes de réponse et le schéma d'erreur.
   - **À dire** : « Toute l'API est documentée en OpenAPI, générée depuis le code Java par springdoc : la documentation ne peut pas mentir sur le code. »
2. **Spec et client générés** : montrer `openapi/openapi.json`, puis `frontend/ng-openapi-gen.json` et `frontend/src/app/api` (après un `npm run build`).
   - **À dire** : « La spec est exportée à chaque build du back. Le front génère son client TypeScript à partir d'elle avant chaque build et chaque test : aucun appel à l'API n'est écrit à la main. »
3. **CI** : montrer `.github/workflows/backend-ci.yml` (étape `git diff --exit-code openapi/openapi.json`) et l'onglet Actions sur GitHub.
   - **À dire** : « Si quelqu'un change l'API sans régénérer la spec, la CI échoue. Et si le front ne compile plus avec le nouveau client, elle échoue aussi : back et front restent synchronisés à la compilation. »
4. **Test de concurrence** : ouvrir `backend/src/test/java/fr/esilv/poolup/bookings/BookingConcurrencyTests.java`.
   - **On voit** : une place, deux passagers qui réservent au même instant depuis deux threads ; une seule réponse 201, l'autre 409, et l'état vérifié en base (rejoué 10 fois).
   - **À dire** : « C'est la règle que le jury va tester en premier. Ce test tourne sur un vrai PostgreSQL avec Testcontainers ; avec une version "lire puis écrire" du décompte, il échoue. »
5. **Couverture** : ouvrir `backend/target/site/jacoco/index.html`.
   - **À dire** : « JaCoCo mesure la couverture des tests unitaires et d'intégration à chaque `./mvnw verify`. »

---

## Si quelque chose ne marche pas pendant la démo

- **Trajets « à venir » déjà passés** : les données ont été chargées un autre jour. Refaire `docker compose down -v` puis `docker compose up -d --build`.
- **Max ou Baptiste a déjà été modifié lors d'une répétition** : même remède, la base repart à zéro.
- **Limites à assumer devant le jury** : voir `docs/limites.md` (par exemple, un trajet ne peut pas être masqué par l'admin, et un compte suspendu garde ses trajets à venir).
