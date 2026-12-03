package fr.esilv.poolup.trips;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
@Tag(name = "Trajets", description = "Publier, chercher, modifier et annuler des trajets")
public class TripController {

    private final TripService tripService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "publishTrip", summary = "Publier un trajet",
            description = "Le conducteur est l'utilisateur connecté. Départ dans le futur, villes différentes, "
                    + "1 à 8 places, prix strictement positif.")
    @ApiResponse(responseCode = "201", description = "Trajet publié")
    @ApiResponse(responseCode = "400", description = "Données invalides (date passée, villes identiques ou inconnues, places hors 1..8, prix <= 0)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public TripResponse publish(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TripRequest request) {
        return tripService.publish(userId(jwt), request);
    }

    /** Search: every filter is optional; {@code date} is a day in France, e.g. {@code 2026-10-03}. */
    @GetMapping
    @Operation(operationId = "searchTrips", summary = "Chercher des trajets",
            description = "Trajets ouverts ou complets pas encore partis, triés par heure de départ. "
                    + "Tous les filtres sont facultatifs ; avec seats, les trajets complets sont exclus.")
    @ApiResponse(responseCode = "200", description = "Trajets trouvés (liste éventuellement vide)")
    @ApiResponse(responseCode = "400", description = "Filtre invalide (date mal formée, places hors 1..8)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<TripResponse> search(
            @Parameter(description = "Id de la ville de départ") @RequestParam(required = false) Long departureCityId,
            @Parameter(description = "Id de la ville d'arrivée") @RequestParam(required = false) Long arrivalCityId,
            @Parameter(description = "Jour de départ (heure de Paris), format AAAA-MM-JJ", example = "2026-12-04")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Nombre minimal de places libres") @RequestParam(required = false) @Min(1) @Max(8) Integer seats) {
        return tripService.search(departureCityId, arrivalCityId, date, seats);
    }

    /** Trips published by the signed-in user (driver dashboard). */
    @GetMapping("/mine")
    @Operation(operationId = "listMyTrips", summary = "Mes trajets (conducteur)",
            description = "Tous les trajets publiés par l'utilisateur connecté, quel que soit leur statut.")
    @ApiResponse(responseCode = "200", description = "Trajets du conducteur")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<TripResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return tripService.listDriverTrips(userId(jwt));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getTrip", summary = "Détail d'un trajet")
    @ApiResponse(responseCode = "200", description = "Trajet trouvé")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public TripResponse get(@PathVariable Long id) {
        return tripService.get(id);
    }

    @PutMapping("/{id}")
    @Operation(operationId = "updateTrip", summary = "Modifier un trajet",
            description = "Réservé au conducteur, avant le départ. Le nombre de places ne peut pas descendre "
                    + "sous le nombre de places déjà réservées.")
    @ApiResponse(responseCode = "200", description = "Trajet modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "L'utilisateur n'est pas le conducteur de ce trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Places déjà réservées, trajet annulé, terminé ou déjà parti",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public TripResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody TripRequest request) {
        return tripService.update(id, userId(jwt), request);
    }

    @PostMapping("/{id}/cancel")
    @Operation(operationId = "cancelTrip", summary = "Annuler un trajet",
            description = "Réservé au conducteur, avant le départ. Annule aussi toutes les réservations du trajet.")
    @ApiResponse(responseCode = "200", description = "Trajet annulé")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "L'utilisateur n'est pas le conducteur de ce trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Trajet déjà annulé, terminé ou déjà parti",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public TripResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return tripService.cancel(id, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/test")
    public String liveTest() {
        return "test trips OK";
    }

    // @PathVariable : lit une valeur dans l'URL
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/echo/{id}")
    public String liveEcho(@org.springframework.web.bind.annotation.PathVariable("id") String id) {
        return "id reçu : " + id;
    }

    // @RequestBody : lit le JSON envoyé dans le corps de la requête
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.PostMapping("/live/body")
    public java.util.Map<String, Object> liveBody(
            @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> body) {
        return java.util.Map.of("module", "trips", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
