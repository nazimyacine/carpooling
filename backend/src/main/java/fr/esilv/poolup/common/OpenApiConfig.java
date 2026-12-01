package fr.esilv.poolup.common;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/**
 * OpenAPI description served at {@code /v3/api-docs} (Swagger UI: {@code /swagger-ui.html}).
 * Every route requires the JWT by default, like in SecurityConfig; the public routes (register, login)
 * remove this requirement with an empty {@code @SecurityRequirements} on their operation.
 */
@Configuration
public class OpenApiConfig {

    /** Name of the security scheme, referenced by the operations. */
    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI poolupOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("PoolUp API")
                        .version("1.0")
                        .description("API REST de PoolUp, application de covoiturage : comptes, trajets, "
                                + "réservations, discussions, notes et administration. "
                                + "Les erreurs suivent le format RFC 9457 (application/problem+json)."))
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Jeton reçu à la connexion (POST /api/auth/login).")))
                // Relative server: the same spec works behind the Angular proxy, in Docker and in tests,
                // and the exported openapi/openapi.json does not depend on the port of the run
                .servers(List.of(new Server().url("/")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
