package fr.esilv.poolup.common;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import fr.esilv.poolup.TestcontainersConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Writes the OpenAPI description to {@code openapi/openapi.json} at the root of the repository on every
 * {@code ./mvnw verify}. The front generates its TypeScript client from this versioned file, without
 * starting the back. The output is stable (keys sorted, 2-space indent, LF line endings), so a
 * {@code git diff} of the file only shows real API changes. Never edit the file by hand.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiSpecExportTests {

    /** Maven runs the tests from {@code backend/}. */
    static final Path SPEC_FILE = Path.of("..", "openapi", "openapi.json").toAbsolutePath().normalize();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void exportsTheSpecToTheRepository() throws Exception {
        // Act
        String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode spec = sortKeys(objectMapper.readTree(json));
        DefaultPrettyPrinter printer = new DefaultPrettyPrinter()
                .withObjectIndenter(new DefaultIndenter("  ", "\n"))
                .withArrayIndenter(new DefaultIndenter("  ", "\n"));
        String content = objectMapper.writer(printer).writeValueAsString(spec) + "\n";

        Files.createDirectories(SPEC_FILE.getParent());
        Files.writeString(SPEC_FILE, content, StandardCharsets.UTF_8);

        // Assert
        JsonNode written = objectMapper.readTree(Files.readString(SPEC_FILE, StandardCharsets.UTF_8));
        assertThat(written.path("info").path("title").asText()).isEqualTo("PoolUp API");
        assertThat(countOperations(written)).isEqualTo(29);
    }

    /** Same document with the keys of every object in alphabetical order; arrays keep their order. */
    private JsonNode sortKeys(JsonNode node) {
        if (node.isObject()) {
            Map<String, JsonNode> sorted = new TreeMap<>();
            node.properties().forEach(entry -> sorted.put(entry.getKey(), sortKeys(entry.getValue())));
            ObjectNode result = objectMapper.createObjectNode();
            sorted.forEach(result::set);
            return result;
        }
        if (node.isArray()) {
            ArrayNode result = objectMapper.createArrayNode();
            node.forEach(element -> result.add(sortKeys(element)));
            return result;
        }
        return node;
    }

    private static int countOperations(JsonNode spec) {
        List<String> operations = new ArrayList<>();
        spec.path("paths").properties().forEach(path -> path.getValue().properties().forEach(method -> {
            if (List.of("get", "put", "post", "delete", "patch").contains(method.getKey())) {
                operations.add(method.getKey() + " " + path.getKey());
            }
        }));
        return operations.size();
    }
}
