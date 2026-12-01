# Plan de fin de projet PoolUp

Établi le 01/12/2026 à partir de l'audit du dépôt (commit `682f860`) et du tableau Jira « PoolUp team ».
**Défense : vendredi 4 décembre 2026.** Le prof a accès au dépôt GitHub : historique, commits et auteurs sont visibles.

## Où on en est

- **Ce qui marche** : tout le back métier (auth, users, cities, trips, bookings, chat, ratings, admin), Flyway, les données de démo, la CI. 86 tests back et 21 tests front passent. Côté front : la connexion, l'inscription et le choix du mode.
- **Ce qui bloque la note** : les 3 exigences obligatoires du prof ne sont pas remplies.
  1. L'API n'est pas exposée en Swagger (springdoc absent, `/v3/api-docs` répond 404).
  2. Le front n'utilise pas de client TypeScript généré depuis la spec : les appels sont écrits à la main.
  3. Rien ne relie la compilation du front à l'API du back.
- **Ce que le jury va tester et qui n'est pas prêt** : la règle 5 (discussion privée, le WebSocket n'est pas protégé) et la règle 7 (notes) ne sont pas testées.
- **Ce qui manque côté front** : tous les écrans après la connexion.

## Principe de répartition

Lignes de code utiles au 01/12 : Nazim environ 2 350, Etienne environ 2 400, Hela environ 1 200, Baptiste environ 1 100.
Pour se rapprocher d'un total équivalent, Hela et Baptiste prennent la plus grosse part du travail restant, et Nazim et Etienne une part réduite.

Pour ne pas mettre la démo en danger, les tâches **indispensables** sont réparties pour être faisables à temps. Les tâches **bonus** sont confiées à Hela et Baptiste : si le temps manque, ce sont elles qu'on coupe.

Objectif à la fin : environ 2 500 à 2 900 lignes utiles chacun.

## Qui fait quoi

| Personne | Indispensable | Bonus |
|---|---|---|
| **Nazim** | SCRUM-17 springdoc et documentation des endpoints, SCRUM-69 export `openapi.json` | SCRUM-75 et SCRUM-42 docs à jour |
| **Hela** | SCRUM-70 génération du client, SCRUM-71 remplacement des appels écrits à la main, SCRUM-72 CI back puis front, SCRUM-35 passager : recherche, carte, détail, réservations | SCRUM-39 écrans admin |
| **Baptiste** | SCRUM-31 sécurité WebSocket, SCRUM-73 tests règles 5 et 7, SCRUM-37 écran messages | SCRUM-38 écrans de notes, SCRUM-40 Docker Compose complet, SCRUM-74 tests unitaires + JaCoCo |
| **Etienne** | SCRUM-36 conducteur : tableau de bord, publier, modifier, annuler, SCRUM-41 scénario de démo | SCRUM-32 points ouverts admin |

Une fois ses tickets finis, Nazim (Scrum Master) relit le code des autres, débloque les problèmes et prépare la défense. Il n'écrit pas le code à la place des autres : chacun commite son propre travail.

## Calendrier

Le client généré conditionne tous les écrans : un écran codé avant devrait voir tous ses appels à l'API réécrits. D'où cet ordre.

### Mardi 1er soir et mercredi 2 matin : débloquer la spec

| Qui | Quoi |
|---|---|
| Nazim | SCRUM-17 puis SCRUM-69. **Prévient le groupe dès que `openapi.json` est sur `main`.** |
| Baptiste | SCRUM-31 et SCRUM-73 (back uniquement, aucune dépendance) |
| Hela | choix et installation du générateur, mise en page de l'écran passager et de la carte Leaflet sans appel API |
| Etienne | mise en page du tableau de bord conducteur et du formulaire de trajet sans appel API |

### Mercredi 2 : brancher le client généré

| Qui | Quoi |
|---|---|
| Hela | SCRUM-70, SCRUM-71, SCRUM-72. **Prévient le groupe dès que le client généré est sur `main`.** Tout le monde fait `git pull`. |
| Les autres | continuent leurs tâches |

### Mercredi 2 soir et jeudi 3 : écrans branchés sur l'API

| Qui | Quoi |
|---|---|
| Hela | SCRUM-35, puis bonus SCRUM-39 |
| Etienne | SCRUM-36, puis SCRUM-41 |
| Baptiste | SCRUM-37, puis bonus SCRUM-38, SCRUM-40, SCRUM-74 |
| Nazim | relecture, docs, préparation de la défense |

Tous les appels à l'API passent par le client généré. Aucun `HttpClient` direct vers `/api`.

### Jeudi 3, 20h : gel du code

- Plus de nouvelle fonctionnalité après 20h. Seulement des corrections de bugs.
- Répétition complète de la démo à 4 avec le scénario d'Etienne, sur une installation propre (`git clone` puis lancement).
- Ce qui n'est pas fini et stable à 20h n'est pas montré.

### Vendredi 4 : défense

## Ordre de coupe si on manque de temps

1. Les 3 exigences du prof : obligatoire.
2. Les règles 5 et 7 testées : le jury va les tester.
3. Les écrans passager, conducteur et messages : un parcours complet à montrer.
4. Bonus, dans cet ordre : notes, admin, Docker Compose complet, tests unitaires.

## Règles pour ne pas se marcher dessus

- **Zones de chacun** :
  - Nazim : `backend/pom.xml`, `common/`, les annotations Swagger des contrôleurs, `docs/`
  - Hela : `frontend/package.json`, config du générateur, `frontend/src/app/core/`, `frontend/src/app/passenger/`, `frontend/src/app/admin/`, `.github/workflows/`
  - Baptiste : `backend/.../chat/`, `backend/.../ratings/`, les tests back, `frontend/src/app/chat/`, `frontend/src/app/ratings/`, `docker-compose.yml` et les Dockerfiles
  - Etienne : `frontend/src/app/driver/`, `db/demo/`
- **Fichiers partagés** (`app.routes.ts`, `app.html`, les contrôleurs pendant que Nazim ajoute les annotations) : `git pull` juste avant, petit commit, `git push` tout de suite après.
- Tant que Nazim documente les endpoints (mercredi matin au plus tard), Baptiste ne touche pas aux contrôleurs chat et ratings : seulement aux tests et à la config WebSocket.
- **Petits commits fréquents**, un par étape logique : le prof voit l'historique.
- Le client TypeScript généré n'est pas versionné à la main et ne compte pas comme code écrit.
- Les règles du CLAUDE.md restent valables : `git pull` en début de session, Conventional Commits, jamais de `push --force`, jamais de mention d'une IA dans le dépôt.
- Un ticket passe en « Terminé » dans Jira seulement s'il remplit la définition de terminé : il compile, les tests passent en local et en CI, la règle métier est testée, l'endpoint apparaît correctement dans Swagger, le code est sur `main`.

## Suivi

- Chacun déplace ses tickets dans Jira (À faire, En cours, Terminé) au moment où il commence et où il finit.
- Message dans le groupe à chaque signal ci-dessus (spec prête, client prêt) et en cas de blocage de plus d'une heure.
