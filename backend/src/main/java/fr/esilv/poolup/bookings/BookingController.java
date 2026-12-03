package fr.esilv.poolup.bookings;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@Tag(name = "Réservations", description = "Réserver des places, consulter et annuler ses réservations")
public class BookingController {

    private final BookingService bookingService;

    /** 201, or 409 if the trip is full, cancelled, departed or already booked by this passenger. */
    @PostMapping("/api/trips/{tripId}/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "bookTrip", summary = "Réserver des places sur un trajet",
            description = "Décompte atomique : même si plusieurs passagers réservent en même temps, "
                    + "jamais plus de réservations que de places. Le trajet passe à FULL à la dernière place.")
    @ApiResponse(responseCode = "201", description = "Réservation confirmée")
    @ApiResponse(responseCode = "400", description = "Nombre de places invalide (hors 1..8)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Réservation de son propre trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Plus assez de places, trajet complet, annulé, déjà parti, ou déjà réservé par ce passager",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public BookingResponse book(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody BookingRequest request) {
        return bookingService.book(tripId, userId(jwt), request.seats());
    }

    /** "Mes réservations": confirmed and cancelled bookings of the signed-in passenger. */
    @GetMapping("/api/bookings/mine")
    @Operation(operationId = "listMyBookings", summary = "Mes réservations (passager)",
            description = "Réservations confirmées et annulées de l'utilisateur connecté, avec le trajet et son statut.")
    @ApiResponse(responseCode = "200", description = "Historique des réservations")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<BookingResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return bookingService.listPassengerBookings(userId(jwt));
    }

    @PostMapping("/api/bookings/{id}/cancel")
    @Operation(operationId = "cancelBooking", summary = "Annuler une réservation",
            description = "Réservé au passager, avant le départ. Les places sont rendues et un trajet FULL redevient OPEN.")
    @ApiResponse(responseCode = "200", description = "Réservation annulée")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "L'utilisateur n'est pas le passager de cette réservation",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Réservation introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Réservation déjà annulée, ou trajet déjà parti ou terminé",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public BookingResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return bookingService.cancel(id, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/api/live/bookings/test")
    public String liveTest() {
        return "test bookings OK";
    }

    // @PathVariable : lit une valeur dans l'URL
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/api/live/bookings/echo/{id}")
    public String liveEcho(@org.springframework.web.bind.annotation.PathVariable("id") String id) {
        return "id reçu : " + id;
    }

    // @RequestBody : lit le JSON envoyé dans le corps de la requête
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.PostMapping("/api/live/bookings/body")
    public java.util.Map<String, Object> liveBody(
            @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> body) {
        return java.util.Map.of("module", "bookings", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
