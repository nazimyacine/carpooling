package fr.esilv.poolup.cities;

import java.util.List;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/cities")
@RequiredArgsConstructor
@Tag(name = "Villes", description = "Villes de référence (chargées par Flyway) avec leurs coordonnées")
public class CityController {

    private final CityService cityService;

    @GetMapping
    @Operation(operationId = "listCities", summary = "Lister les villes",
            description = "Toutes les villes de référence, triées par nom, avec latitude et longitude pour la carte.")
    @ApiResponse(responseCode = "200", description = "Liste des villes")
    @ApiResponse(responseCode = "401", description = "Non connecté",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<CityResponse> list() {
        return cityService.listCities();
    }

    // ===== LIVE CODING : modèles à copier =====

    // Sans paramètre : renvoie un simple texte
    @io.swagger.v3.oas.annotations.Hidden
    @org.springframework.web.bind.annotation.GetMapping("/live/test")
    public String liveTest() {
        return "test cities OK";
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
        return java.util.Map.of("module", "cities", "message", "texte reçu : " + body.get("texte"), "body", body);
    }
}
