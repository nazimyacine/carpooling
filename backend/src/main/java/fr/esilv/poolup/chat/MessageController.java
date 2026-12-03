package fr.esilv.poolup.chat;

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
@RequestMapping("/api/trips")
@RequiredArgsConstructor
@Tag(name = "Discussions", description = "Messages d'un trajet, réservés au conducteur et aux passagers confirmés")
public class MessageController {

    private final MessageService messageService;

    @GetMapping("/{tripId}/messages")
    @Operation(operationId = "listTripMessages", summary = "Lire la discussion d'un trajet",
            description = "Messages du trajet, du plus ancien au plus récent.")
    @ApiResponse(responseCode = "200", description = "Messages de la discussion")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Ni conducteur ni passager confirmé de ce trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<MessageResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return messageService.listMessages(tripId, userId(jwt));
    }

    @PostMapping("/{tripId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "sendTripMessage", summary = "Envoyer un message",
            description = "Ajoute un message à la discussion du trajet.")
    @ApiResponse(responseCode = "201", description = "Message envoyé")
    @ApiResponse(responseCode = "400", description = "Message vide ou trop long (2000 caractères maximum)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Ni conducteur ni passager confirmé de ce trajet",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Trajet introuvable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public MessageResponse send(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody MessageRequest request) {
        return messageService.sendMessage(tripId, userId(jwt), request.content());
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/chat/test")
    public String liveTest() {
        return "test chat OK";
    }

    // @PathVariable : lit une valeur dans l'URL
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/chat/echo/{id}")
    public String liveEcho(@org.springframework.web.bind.annotation.PathVariable("id") String id) {
        return "id reçu : " + id;
    }

    // @RequestBody : lit le JSON envoyé dans le corps de la requête
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.PostMapping("/live/chat/body")
    public java.util.Map<String, Object> liveBody(
            @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> body) {
        return java.util.Map.of("module", "chat", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
