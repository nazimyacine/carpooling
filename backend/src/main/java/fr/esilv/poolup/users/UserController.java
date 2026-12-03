package fr.esilv.poolup.users;

import jakarta.validation.Valid;

import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Profil", description = "Profil de l'utilisateur connecté et sa voiture")
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    @Operation(operationId = "getMyProfile", summary = "Voir mon profil")
    @ApiResponse(responseCode = "200", description = "Profil de l'utilisateur connecté")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return userService.getProfile(Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/me")
    @Operation(operationId = "updateMyProfile", summary = "Modifier mon profil",
            description = "Met à jour le prénom, le nom et le modèle de voiture (facultatif).")
    @ApiResponse(responseCode = "200", description = "Profil mis à jour")
    @ApiResponse(responseCode = "400", description = "Données invalides",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(Long.valueOf(jwt.getSubject()), request);
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/test")
    public String liveTest() {
        return "test users OK";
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
        return java.util.Map.of("module", "users", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
