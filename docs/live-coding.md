# Live coding : fiche

Branche `live-coding` uniquement (jamais sur `main`).

## Lancer en dev

```powershell
docker compose stop backend frontend   # la base (db) reste lancée
cd backend;  .\mvnw spring-boot:run    # terminal 1
cd frontend; npm start                 # terminal 2
```

Ouvrir http://localhost:4200.
- **Front** : se recharge tout seul à chaque sauvegarde.
- **Back** : il faut l'arrêter (Ctrl+C) et relancer `.\mvnw spring-boot:run` après chaque modification.
- Si le back refuse de démarrer avec « Port 8080 was already in use », un autre back tourne encore : le fermer d'abord.

## La règle

Toute URL de test sous `/api/live/...` ou `/api/<module>/live/...` marche **sans jeton**
(`SecurityConfig` : `.requestMatchers("/api/live/**", "/api/*/live/**").permitAll()`, placé avant la règle admin).
Le reste de l'API est toujours protégé.

## Où sont les modèles

| Contrôleur | URLs de test | Pages front qui les appellent |
|---|---|---|
| AuthController | `/api/auth/live/...` | connexion / inscription |
| UserController | `/api/users/live/...` | (aucune) |
| CityController | `/api/cities/live/...` | (aucune) |
| TripController | `/api/trips/live/...` | recherche, détail trajet, tableau de bord, publier / modifier |
| BookingController | `/api/live/bookings/...` | mes réservations |
| MessageController | `/api/trips/live/chat/...` | messages (liste + discussion) |
| RatingController | `/api/live/ratings/...` | profil |
| ReportController | `/api/reports/live/...` | (aucune) |
| AdminController | `/api/admin/live/...` | signalements, utilisateurs, trajets (admin) |

Back : les 3 méthodes `liveTest`, `liveEcho`, `liveBody` à la fin de chaque contrôleur.
Front : les 3 méthodes `testSimple`, `testPathVariable`, `testBody` à la fin du `.ts`, et en bas du template
un `<div class="live-test">` avec 3 boutons, **chacun caché** par son propre attribut `hidden`.
Pour afficher un bouton, enlever le mot `hidden` sur ce bouton seulement (le front se recharge tout seul) ;
les deux autres restent cachés. Remettre `hidden` ensuite.

## Les 3 modèles côte à côte

### 1. Sans paramètre

Back (à la fin du contrôleur) :
```java
@io.swagger.v3.oas.annotations.Hidden
@org.springframework.web.bind.annotation.GetMapping("/live/test")
public String liveTest() {
    return "test trips OK";
}
```
Front (dans le `.ts`) :
```ts
testSimple(): void {
  fetch('/api/trips/live/test')
    .then(response => response.text())
    .then(text => alert(text));
}
```

### 2. @PathVariable (valeur dans l'URL)

```java
@io.swagger.v3.oas.annotations.Hidden
@org.springframework.web.bind.annotation.GetMapping("/live/echo/{id}")
public String liveEcho(@org.springframework.web.bind.annotation.PathVariable("id") String id) {
    return "id reçu : " + id;
}
```
```ts
testPathVariable(): void {
  fetch('/api/trips/live/echo/42')
    .then(response => response.text())
    .then(text => alert(text));
}
```

### 3. @RequestBody (JSON dans le corps)

```java
@io.swagger.v3.oas.annotations.Hidden
@org.springframework.web.bind.annotation.PostMapping("/live/body")
public java.util.Map<String, Object> liveBody(
        @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> body) {
    return java.util.Map.of("module", "trips", "message", "texte reçu : " + body.get("texte"), "body", body);
}
```
```ts
testBody(): void {
  fetch('/api/trips/live/body', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ texte: 'hello' })
  })
    .then(response => response.text())
    .then(text => alert(text));
}
```

Bouton dans le `.html` (ou le template inline) :
```html
<button type="button" (click)="testBody()">body</button>
```

## Pour en faire un nouveau

1. **Back** : copier une méthode, changer **le nom de la méthode**, **l'URL** (en restant sous `.../live/...`) et **ce qu'elle renvoie**. Le préfixe `@RequestMapping` de la classe s'ajoute devant (ex. `/api/trips` + `/live/test`). Garder `@Hidden` pour ne pas modifier la spec OpenAPI. Relancer le back.
2. **Front** : copier une méthode `test...()`, changer **son nom**, **l'URL du `fetch`** (et le body si POST). Ajouter un bouton `(click)="nouveauNom()"`.
3. Tester d'abord sans le front : `curl http://localhost:8080/api/trips/live/test`.
