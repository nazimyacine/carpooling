# PoolUp : application de covoiturage

Projet de software engineering, ESILV. Équipe de 4 personnes, 4 semaines.

Des conducteurs publient leurs trajets. Des passagers les trouvent sur une carte, réservent une ou plusieurs places et discutent avec le conducteur avant le départ. Après le trajet, chacun peut noter les personnes avec qui il a voyagé.

Le projet met l'accent sur la solidité de l'ingénierie plutôt que sur le nombre de fonctionnalités : jamais une place vendue deux fois, des données protégées, une API testée et documentée.

## Fonctionnalités

Un seul compte pour tout le monde : à la connexion, on choisit le mode **passager** ou **conducteur**, et on peut en changer à tout moment depuis le bandeau. Un espace **administrateur** est réservé aux modérateurs.

**Passager**
- Chercher un trajet par ville de départ, ville d'arrivée, date et nombre de places
- Voir les trajets sur une carte
- Réserver une ou plusieurs places, annuler, consulter son historique
- Discuter avec le conducteur

**Conducteur**
- Publier un trajet : villes, point de rendez-vous, horaire, nombre de places, prix
- Modifier ou annuler ses trajets (annuler un trajet annule toutes ses réservations)
- Voir qui a réservé et combien de places restent
- Discuter avec ses passagers

**Notation**
- Une fois le trajet terminé, le passager peut noter le conducteur, et le conducteur chacun de ses passagers (note de 1 à 5, commentaire facultatif)
- On ne note que les personnes avec qui on a réellement voyagé, une seule fois par trajet

**Administrateur**
- Traiter les signalements des utilisateurs
- Masquer un trajet, supprimer un message, suspendre un compte

## Garanties

- **Pas de surréservation** : même si deux passagers réservent la dernière place à la même seconde, un seul l'obtient. Ce scénario est rejoué par un test automatisé.
- **Chacun ne touche qu'à ses données** : le serveur vérifie toujours le propriétaire, indépendamment de ce qu'affiche l'interface.
- **Discussions privées** : seuls le conducteur et les passagers confirmés d'un trajet peuvent lire et écrire dans sa discussion.
- **Données cohérentes** : des contraintes en base de données bloquent les incohérences même en cas de bug dans le code.

## Stack technique

| Partie | Technologies |
|---|---|
| Back | Java 21, Spring Boot 3, Spring Security (JWT), Spring Data JPA, WebSocket (STOMP) |
| Base de données | PostgreSQL 16, migrations Flyway |
| Front | Angular, Leaflet + OpenStreetMap pour la carte |
| Tests | JUnit 5, Testcontainers (PostgreSQL réel) |
| Outillage | Docker Compose, GitHub Actions, Swagger (springdoc) |

## Organisation du dépôt

```
backend/             application Spring Boot (API REST + WebSocket)
frontend/            application Angular
docs/                documents de conception et maquettes
openapi/openapi.json spec OpenAPI de l'API, réécrite par "cd backend && ./mvnw verify" : ne pas modifier à la main
docker-compose.yml   lancement de l'ensemble en une commande
```

## Lancer le projet

### Prérequis

- Pour tout lancer : Docker (avec Docker Compose) uniquement.
- Pour développer : Java 21, Node.js 24 et npm, Docker (base de données et tests d'intégration).

### Tout lancer avec Docker Compose

```bash
cp .env.example .env        # puis adapter JWT_SECRET et POSTGRES_PASSWORD
docker compose up -d --build
```

Ouvrir http://localhost:8000 (port modifiable par `POOLUP_PORT` dans `.env`). Trois conteneurs démarrent dans l'ordre : la base (`db`), le back (`backend`, une fois la base prête, avec les données de démo) et le front (`frontend`, une fois le back prêt). Le front (nginx) sert l'application et relaie `/api/`, `/ws` (WebSocket du chat) et Swagger vers le back, qui n'est pas exposé directement.

- Sans `.env`, les valeurs de développement s'appliquent (à ne jamais utiliser en production).
- Le mot de passe de la base n'est lu qu'à la création du volume : pour le changer ensuite, repartir d'une base vide avec `docker compose down -v` (efface **toutes** les données locales).
- Arrêter : `docker compose down`. État des conteneurs : `docker compose ps`.

### Lancer le back seul

```bash
docker compose up -d db                                         # base seule, port 5432
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Back sur http://localhost:8080 (le profil `demo` charge les données de démo).

### Lancer le front seul

```bash
cd frontend && npm ci && npm start
```

Front sur http://localhost:4200, qui relaie `/api/` vers le back lancé sur le port 8080.

### Lancer les tests

```bash
cd backend && ./mvnw verify                 # Docker doit tourner (Testcontainers)
cd frontend && npm test -- --watch=false
```

`./mvnw verify` réécrit aussi `openapi/openapi.json` : le commiter avec le code quand l'API change.

### Documentation de l'API

Swagger UI : http://localhost:8080/swagger-ui.html (back lancé seul) ou http://localhost:8000/swagger-ui/index.html (Docker Compose). Spec brute : `/v3/api-docs`, et copie versionnée dans `openapi/openapi.json`.

### Comptes de démo

Mot de passe `demo1234` pour tous : `admin@demo.poolup.fr` (administrateur), `karim@demo.poolup.fr` (conducteur), `lea@demo.poolup.fr` (passagère). Liste complète dans `docs/avancement.md`.

## Documentation

Le dossier [`docs/`](docs/) contient :
- [`conception.pdf`](docs/conception.pdf) : règles métier, architecture, modèle de données, parcours et cycle de vie d'un trajet
- [`maquettes.pdf`](docs/maquettes.pdf) : maquettes de tous les écrans

## Équipe

| Nom | Rôle |
|---|---|
| MARSEILLE Baptiste | _À compléter_ |
| PADELO Etienne | _À compléter_ |
| MOUAKHAR Hela | _À compléter_ |
| BOUGADOUM Nazim | _À compléter_ |
