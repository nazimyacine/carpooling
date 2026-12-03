package fr.esilv.poolup.admin;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import fr.esilv.poolup.trips.TripResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

/**
 * Administration screens. Every route is under {@code /api/admin/**}, reserved to the ADMIN role by
 * SecurityConfig. A report is handled in two calls: the action (delete the message, suspend the account),
 * then {@code resolve}; "Classer sans suite" is {@code resolve} alone.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Administration", description = "Signalements, comptes, modération des messages et trajets (rôle ADMIN)")
public class AdminController {

    private final ReportService reportService;
    private final AdminService adminService;

    /** {@code status} OPEN ("À traiter") or RESOLVED ("Traités"); all reports if omitted. */
    @GetMapping("/reports")
    @Operation(operationId = "listReports", summary = "Lister les signalements",
            description = "Du plus récent au plus ancien, avec l'auteur, la cible et la personne concernée.")
    @ApiResponse(responseCode = "200", description = "Signalements")
    @ApiResponse(responseCode = "400", description = "Statut inconnu",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<AdminReportResponse> reports(
            @Parameter(description = "OPEN (à traiter) ou RESOLVED (traités) ; tous si absent")
            @RequestParam(required = false) ReportStatus status) {
        return reportService.list(status);
    }

    @PostMapping("/reports/{id}/resolve")
    @Operation(operationId = "resolveReport", summary = "Classer un signalement",
            description = "Après l'action (message supprimé, compte suspendu) ou sans suite.")
    @ApiResponse(responseCode = "200", description = "Signalement classé")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Signalement introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Signalement déjà traité",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public AdminReportResponse resolve(@PathVariable Long id) {
        return reportService.resolve(id);
    }

    @GetMapping("/users")
    @Operation(operationId = "listUsers", summary = "Lister les utilisateurs",
            description = "Recherche facultative dans l'email, le prénom et le nom.")
    @ApiResponse(responseCode = "200", description = "Utilisateurs")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<AdminUserResponse> users(
            @Parameter(description = "Texte cherché dans l'email, le prénom et le nom")
            @RequestParam(required = false) String query) {
        return adminService.listUsers(query);
    }

    @PostMapping("/users/{id}/suspend")
    @Operation(operationId = "suspendUser", summary = "Suspendre un compte",
            description = "Le compte ne peut plus se connecter et son jeton actuel est refusé dès la requête suivante.")
    @ApiResponse(responseCode = "200", description = "Compte suspendu")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Un compte administrateur ne peut pas être suspendu",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public AdminUserResponse suspend(@PathVariable Long id) {
        return adminService.suspend(id);
    }

    @PostMapping("/users/{id}/reactivate")
    @Operation(operationId = "reactivateUser", summary = "Réactiver un compte")
    @ApiResponse(responseCode = "200", description = "Compte réactivé")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public AdminUserResponse reactivate(@PathVariable Long id) {
        return adminService.reactivate(id);
    }

    @DeleteMapping("/messages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteMessage", summary = "Supprimer un message",
            description = "Modération : le message disparaît de la discussion pour tout le monde.")
    @ApiResponse(responseCode = "204", description = "Message supprimé")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Message introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public void deleteMessage(@PathVariable Long id) {
        adminService.deleteMessage(id);
    }

    @GetMapping("/trips")
    @Operation(operationId = "listAllTrips", summary = "Lister tous les trajets",
            description = "Tous les trajets, quel que soit leur statut, départ le plus tardif en premier.")
    @ApiResponse(responseCode = "200", description = "Trajets")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<TripResponse> trips() {
        return adminService.listTrips();
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/test")
    public String liveTest() {
        return "test admin OK";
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
        return java.util.Map.of("module", "admin", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
