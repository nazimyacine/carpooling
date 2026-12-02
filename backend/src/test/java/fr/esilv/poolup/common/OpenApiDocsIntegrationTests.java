package fr.esilv.poolup.common;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import fr.esilv.poolup.TestcontainersConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The OpenAPI description is a requirement of the project and the source of the generated TypeScript client:
 * every endpoint must be in it, with a stable operationId, the right security and no technical parameter.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsIntegrationTests {

    /** The REST operations of the API, as "METHOD path". */
    private static final Map<String, String> EXPECTED_OPERATIONS = Map.ofEntries(
            Map.entry("POST /api/auth/register", "register"),
            Map.entry("POST /api/auth/login", "login"),
            Map.entry("GET /api/auth/me", "getCurrentUser"),
            Map.entry("GET /api/users/me", "getMyProfile"),
            Map.entry("PUT /api/users/me", "updateMyProfile"),
            Map.entry("GET /api/cities", "listCities"),
            Map.entry("POST /api/trips", "publishTrip"),
            Map.entry("GET /api/trips", "searchTrips"),
            Map.entry("GET /api/trips/mine", "listMyTrips"),
            Map.entry("GET /api/trips/{id}", "getTrip"),
            Map.entry("PUT /api/trips/{id}", "updateTrip"),
            Map.entry("POST /api/trips/{id}/cancel", "cancelTrip"),
            Map.entry("POST /api/trips/{tripId}/bookings", "bookTrip"),
            Map.entry("GET /api/bookings/mine", "listMyBookings"),
            Map.entry("POST /api/bookings/{id}/cancel", "cancelBooking"),
            Map.entry("GET /api/trips/{tripId}/messages", "listTripMessages"),
            Map.entry("POST /api/trips/{tripId}/messages", "sendTripMessage"),
            Map.entry("POST /api/trips/{tripId}/ratings", "rateTripMember"),
            Map.entry("GET /api/trips/{tripId}/ratings", "listTripRatings"),
            Map.entry("GET /api/trips/{tripId}/rating-candidates", "listDriverRatingCandidates"),
            Map.entry("GET /api/users/{userId}/ratings", "getUserRatingSummary"),
            Map.entry("POST /api/reports", "submitReport"),
            Map.entry("GET /api/admin/reports", "listReports"),
            Map.entry("POST /api/admin/reports/{id}/resolve", "resolveReport"),
            Map.entry("GET /api/admin/users", "listUsers"),
            Map.entry("POST /api/admin/users/{id}/suspend", "suspendUser"),
            Map.entry("POST /api/admin/users/{id}/reactivate", "reactivateUser"),
            Map.entry("DELETE /api/admin/messages/{id}", "deleteMessage"),
            Map.entry("GET /api/admin/trips", "listAllTrips"));

    private static final Set<String> PUBLIC_OPERATIONS = Set.of("register", "login");

    private static final Set<String> HTTP_METHODS = Set.of("get", "put", "post", "delete", "patch");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode spec;

    @BeforeEach
    void loadSpec() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        spec = objectMapper.readTree(json);
    }

    @Test
    void specIsServedWithoutTokenAndDescribesThePoolUpApi() {
        // Assert
        assertThat(spec.path("info").path("title").asText()).isEqualTo("PoolUp API");
        assertThat(spec.path("components").path("securitySchemes").path(OpenApiConfig.BEARER_AUTH)
                .path("scheme").asText()).isEqualTo("bearer");
    }

    @Test
    void swaggerUiIsServedWithoutToken() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/swagger-ui/index.html"));
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void everyEndpointIsDocumentedWithItsOperationId() {
        // Arrange
        Set<String> expectedPaths = new TreeSet<>();
        EXPECTED_OPERATIONS.keySet().forEach(key -> expectedPaths.add(key.substring(key.indexOf(' ') + 1)));

        // Act
        Map<String, String> actual = new HashMap<>();
        operations().forEach(op -> actual.put(op.method().toUpperCase() + " " + op.path(), op.node().path("operationId").asText()));

        // Assert
        assertThat(expectedPaths).hasSize(24);
        assertThat(fieldNames(spec.path("paths"))).containsExactlyInAnyOrderElementsOf(expectedPaths);
        assertThat(actual).hasSize(29).isEqualTo(EXPECTED_OPERATIONS);
    }

    @Test
    void operationIdsAreUniqueSummariesAndTagsArePresent() {
        // Act
        List<String> ids = operations().stream().map(op -> op.node().path("operationId").asText()).toList();
        // Assert
        assertThat(ids).doesNotHaveDuplicates();
        operations().forEach(op -> {
            assertThat(op.node().path("summary").asText()).as("summary of %s", op).isNotBlank();
            assertThat(op.node().path("tags")).as("tags of %s", op).isNotEmpty();
        });
    }

    @Test
    void authenticatedUserParameterNeverAppearsInTheSpec() {
        // Assert
        operations().forEach(op -> op.node().path("parameters").forEach(parameter ->
                assertThat(parameter.path("name").asText()).as("parameter of %s", op)
                        .isNotIn("jwt", "principal", "authentication")));
    }

    @Test
    void onlyRegisterAndLoginArePublic() {
        // Assert
        // Global requirement: bearer JWT on every operation that does not override it
        assertThat(spec.path("security").toString()).contains(OpenApiConfig.BEARER_AUTH);
        operations().forEach(op -> {
            String operationId = op.node().path("operationId").asText();
            JsonNode security = op.node().path("security");
            if (PUBLIC_OPERATIONS.contains(operationId)) {
                assertThat(security.isArray() && security.isEmpty()).as("%s must be public", operationId).isTrue();
            } else {
                assertThat(security.isMissingNode()).as("%s must keep the global JWT requirement", operationId).isTrue();
            }
        });
    }

    @Test
    void errorResponsesUseTheProblemDetailSchema() {
        // Assert
        operations().forEach(op -> op.node().path("responses").properties().forEach(response -> {
            if (response.getKey().startsWith("4")) {
                JsonNode problem = response.getValue().path("content").path("application/problem+json");
                assertThat(problem.path("schema").path("$ref").asText())
                        .as("%s %s", op, response.getKey()).endsWith("/ProblemDetail");
            }
        }));
        operations().stream()
                .filter(op -> !PUBLIC_OPERATIONS.contains(op.node().path("operationId").asText()))
                .forEach(op -> assertThat(op.node().path("responses").has("401")).as("401 on %s", op).isTrue());
        operations().stream()
                .filter(op -> op.path().startsWith("/api/admin/"))
                .forEach(op -> assertThat(op.node().path("responses").has("403")).as("403 on %s", op).isTrue());
    }

    @Test
    void nestedAdminSchemasHaveExplicitNames() {
        // Assert
        assertThat(fieldNames(spec.path("components").path("schemas")))
                .contains("AdminReportPerson", "AdminReportTarget", "ProblemDetail")
                .doesNotContain("Person", "Target");
    }

    private List<Operation> operations() {
        List<Operation> operations = new ArrayList<>();
        spec.path("paths").properties().forEach(path -> path.getValue().properties().forEach(method -> {
            if (HTTP_METHODS.contains(method.getKey())) {
                operations.add(new Operation(method.getKey(), path.getKey(), method.getValue()));
            }
        }));
        return operations;
    }

    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    private record Operation(String method, String path, JsonNode node) {
        @Override
        public String toString() {
            return method.toUpperCase() + " " + path;
        }
    }
}
