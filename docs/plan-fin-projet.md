# Plan de fin de projet PoolUp

Mis à jour le 01/12/2026 au soir.
**Défense : vendredi 4 décembre 2026.** Le prof a accès au dépôt GitHub : historique, commits et auteurs sont visibles.

## Où on en est

- **Fait** : tout le back métier, Flyway, données de démo, CI, connexion et choix du mode côté front.
- **Fait ce soir (SCRUM-17)** : l'API est exposée et documentée en OpenAPI. Swagger UI sur http://localhost:8080/swagger-ui.html, spec sur `/v3/api-docs`, 28 opérations, 94 tests verts, CI verte.
- **Reste pour les exigences du prof** : exporter la spec dans un fichier, générer le client TypeScript depuis cette spec, et brancher la génération dans le build et la CI pour que back et front restent synchronisés.
- **Reste pour le jury** : sécuriser le WebSocket et tester les règles 5 (discussion privée) et 7 (notes).
- **Reste côté front** : tous les écrans après la connexion.

## Organisation

- **Ce soir (mardi 1er)** : Nazim, Hela et Baptiste font quasiment tout ce qui reste.
- **Demain (mercredi 2)** : Etienne fait sa partie, laissée exprès pour lui.
- Hela et Baptiste ont la plus grosse part, parce qu'ils ont le moins contribué jusqu'ici. Nazim prend les tâches courtes et relit.
- **Chaque étape = un seul ticket.** On le finit, on le pousse, on passe au suivant.

## Ce soir : chacun dans l'ordre

### Nazim

| Étape | Ticket | Contenu |
|---|---|---|
| 1 | SCRUM-69 | Exporter `openapi.json` pendant le build du back. **Prévenir Hela dès que c'est sur `main`.** |
| 2 | SCRUM-40 | Docker Compose complet : front, back et base en une commande |
| 3 | SCRUM-75 | Mettre `docs/avancement.md` à jour |
| En continu | | Relire et débloquer Hela et Baptiste, sans coder à leur place |

### Hela

| Étape | Ticket | Contenu |
|---|---|---|
| 1 | SCRUM-70 | Installer et configurer le générateur de client TypeScript, lancé avant le build et les tests. En attendant `openapi.json`, on peut déjà tester avec le back lancé (`/v3/api-docs`). |
| 2 | SCRUM-71 | Remplacer les appels écrits à la main de `auth.service.ts` par le client généré. **Prévenir Baptiste dès que c'est sur `main`.** |
| 3 | SCRUM-72 | CI : la spec du back, puis la génération, puis le build du front |
| 4 | SCRUM-35 | Écrans passager : recherche, carte Leaflet, détail du trajet, mes réservations |
| 5 | SCRUM-36 | Écrans conducteur : tableau de bord, publier, modifier, annuler |

### Baptiste

| Étape | Ticket | Contenu |
|---|---|---|
| 1 | SCRUM-31 | Sécuriser le WebSocket : jeton vérifié à la connexion STOMP, abonnement à un trajet réservé à ses membres (règle 5), avec un test |
| 2 | SCRUM-73 | Tests de la règle 7 (4 refus + succès) et de la règle 5 en REST (refus d'un non-participant + succès) |
| 3 | SCRUM-37 | Écran messages avec client STOMP (à commencer une fois le client généré sur `main`) |
| 4 | SCRUM-38 | Écrans de notes : formulaires passager et conducteur, moyenne affichée |
| Bonus | SCRUM-74 | Tests unitaires des services et JaCoCo |

Les étapes 1 et 2 de Baptiste sont uniquement côté back : elles ne dépendent de rien et peuvent démarrer tout de suite.

## Demain (mercredi 2) : Etienne

| Étape | Ticket | Contenu |
|---|---|---|
| 1 | SCRUM-32 | Trancher les points ouverts admin (avec l'équipe, 15 minutes) |
| 2 | SCRUM-39 | Écrans admin : signalements, utilisateurs, trajets |
| 3 | SCRUM-41 | Écrire le scénario de démo et le préparer avec les données de démo |

Mercredi, les autres finissent ce qui n'a pas été terminé mardi soir et corrigent les bugs.

## Jeudi 3

- **20h : gel du code.** Après 20h, uniquement des corrections de bugs.
- Répétition complète de la démo à 4 avec le scénario d'Etienne, sur une installation propre (`git clone` puis `docker compose up`).
- Ce qui n'est pas fini et stable à 20h n'est pas montré.

## Ordre de coupe si on manque de temps

1. Les exigences du prof : obligatoire.
2. Les règles 5 et 7 testées : le jury va les tester.
3. Les écrans passager, conducteur et messages : un parcours complet à montrer.
4. Ensuite seulement : notes, admin, tests unitaires.

## Règles pour ne pas se marcher dessus

- **Zones de chacun** :
  - Nazim : `backend/pom.xml`, `common/`, `docker-compose.yml`, Dockerfiles, `docs/`
  - Hela : `frontend/package.json`, config du générateur, `frontend/src/app/core/`, `frontend/src/app/passenger/`, `frontend/src/app/driver/`, `.github/workflows/`
  - Baptiste : `backend/.../chat/`, `backend/.../ratings/`, les tests back, `frontend/src/app/chat/`, `frontend/src/app/ratings/`
  - Etienne : `frontend/src/app/admin/`, `db/demo/`
- **Fichiers partagés** (`app.routes.ts`, `app.html`, `package.json`) : `git pull` juste avant, petit commit, `git push` tout de suite après.
- **Tous les appels à l'API passent par le client généré.** Aucun `HttpClient` direct vers `/api`. Si un endpoint manque ou est mal décrit dans la spec, prévenir Nazim au lieu de contourner.
- Le client TypeScript généré ne se modifie jamais à la main.
- **Petits commits fréquents**, un par étape logique : le prof voit l'historique.
- Les règles du CLAUDE.md restent valables : `git pull` en début de session, Conventional Commits, jamais de `push --force`, jamais de mention d'une IA dans le dépôt.
- Un ticket passe en « Terminé » dans Jira seulement s'il remplit la définition de terminé : il compile, les tests passent en local et en CI, la règle métier est testée, l'endpoint apparaît correctement dans Swagger, le code est sur `main`.

## Suivi

- Chacun déplace ses tickets dans Jira (À faire, En cours, Terminé) quand il commence et quand il finit.
- Message dans le groupe à chaque signal (spec exportée, client généré prêt) et en cas de blocage de plus de 30 minutes.
