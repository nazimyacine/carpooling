package fr.esilv.poolup.ratings;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Notes", description = "Notes après un trajet terminé et moyenne d'un utilisateur")
public class RatingController {

    private final RatingService ratingService;

    @PostMapping("/trips/{tripId}/ratings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "rateTripMember", summary = "Noter une personne du trajet",
            description = "Trajet COMPLETED uniquement. Un passager confirmé note le conducteur, le conducteur note "
                    + "ses passagers confirmés. Une seule note par personne et par trajet, définitive.")
    @ApiResponse(responseCode = "201", description = "Note enregistrée")
    @ApiResponse(responseCode = "400", description = "Données invalides (note hors 1..5, commentaire trop long)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "L'utilisateur n'a pas voyagé avec la personne notée sur ce trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet ou personne notée introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Trajet non terminé, note de soi-même, ou personne déjà notée pour ce trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public RatingResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody RatingRequest request) {
        return ratingService.createRating(tripId, userId(jwt), request);
    }

    @GetMapping("/trips/{tripId}/ratings")
    @Operation(operationId = "listTripRatings", summary = "Notes d'un trajet",
            description = "Notes données sur ce trajet, de la plus récente à la plus ancienne (liste vide si aucune).")
    @ApiResponse(responseCode = "200", description = "Notes du trajet")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<RatingResponse> listForTrip(@PathVariable Long tripId) {
        return ratingService.listTripRatings(tripId);
    }

    @GetMapping("/trips/{tripId}/rating-candidates")
    @Operation(operationId = "listDriverRatingCandidates", summary = "Lister les passagers que le conducteur peut noter",
            description = "Réservé au conducteur du trajet terminé. Renvoie les passagers confirmés qu’il n’a pas encore notés.")
    @ApiResponse(responseCode = "200", description = "Passagers à noter, liste vide si aucun")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "L’utilisateur n’est pas le conducteur du trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Trajet non terminé",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<RatingCandidateResponse> listDriverRatingCandidates(@AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId) {
        return ratingService.listDriverRatingCandidates(tripId, userId(jwt));
    }

    @GetMapping("/users/{userId}/ratings")
    @Operation(operationId = "getUserRatingSummary", summary = "Note moyenne d'un utilisateur",
            description = "Moyenne et nombre de notes reçues, calculés à la lecture (0 et 0 si aucune note).")
    @ApiResponse(responseCode = "200", description = "Moyenne et nombre de notes")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public UserRatingSummary summary(@PathVariable Long userId) {
        return ratingService.getUserSummary(userId);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/ratings/test")
    public String liveTest() {
        return "test ratings OK";
    }

    // @PathVariable : lit une valeur dans l'URL
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/ratings/echo/{id}")
    public String liveEcho(@org.springframework.web.bind.annotation.PathVariable("id") String id) {
        return "id reçu : " + id;
    }

    // @RequestBody : lit le JSON envoyé dans le corps de la requête
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.PostMapping("/live/ratings/body")
    public java.util.Map<String, Object> liveBody(
            @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> body) {
        return java.util.Map.of("module", "ratings", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
