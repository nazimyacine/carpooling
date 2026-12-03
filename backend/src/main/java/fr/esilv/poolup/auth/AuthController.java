package fr.esilv.poolup.auth;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import fr.esilv.poolup.auth.dto.AuthResponse;
import fr.esilv.poolup.auth.dto.LoginRequest;
import fr.esilv.poolup.auth.dto.RegisterRequest;
import fr.esilv.poolup.users.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentification", description = "Inscription, connexion et compte connecté")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements // public route: no JWT required
    @Operation(operationId = "register", summary = "Créer un compte",
            description = "Crée un compte USER actif et renvoie directement un jeton, comme une connexion.")
    @ApiResponse(responseCode = "201", description = "Compte créé, jeton renvoyé")
    @ApiResponse(responseCode = "400", description = "Données invalides (champ manquant, email mal formé...)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Un compte existe déjà avec cet email",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @SecurityRequirements // public route: no JWT required
    @Operation(operationId = "login", summary = "Se connecter",
            description = "Vérifie l'email et le mot de passe et renvoie un jeton JWT valable 24 h.")
    @ApiResponse(responseCode = "200", description = "Connexion réussie, jeton renvoyé")
    @ApiResponse(responseCode = "400", description = "Données invalides",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Email ou mot de passe incorrect",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Compte suspendu",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** The account behind the token sent with the request. */
    @GetMapping("/me")
    @Operation(operationId = "getCurrentUser", summary = "Compte connecté",
            description = "Renvoie le compte correspondant au jeton envoyé (utilisé par le front pour revalider la session).")
    @ApiResponse(responseCode = "200", description = "Compte connecté")
    @ApiResponse(responseCode = "401", description = "Jeton absent, invalide, expiré ou compte suspendu",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.currentUser(Long.valueOf(jwt.getSubject()));
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/test")
    public String liveTest() {
        return "test auth OK";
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
        return java.util.Map.of("module", "auth", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
