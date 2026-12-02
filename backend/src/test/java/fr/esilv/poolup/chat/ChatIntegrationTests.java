package fr.esilv.poolup.chat;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.esilv.poolup.TestcontainersConfiguration;
import fr.esilv.poolup.TripTestData;
import fr.esilv.poolup.TripTestData.Member;
import fr.esilv.poolup.auth.JwtService;
import fr.esilv.poolup.trips.TripStatus;
import fr.esilv.poolup.users.UserRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ChatIntegrationTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserRepository users;
    @Autowired
    private JwtService jwtService;

    @Test
    void nonParticipantCannotReadOrWriteDiscussion() throws Exception {
        // Arrange
        TripTestData data = new TripTestData(jdbc, users, jwtService);
        long tripId = data.trip(data.member(), TripStatus.OPEN);
        Member outsider = data.member();

        // Act & Assert
        list(tripId, outsider).andExpect(status().isForbidden());
        send(tripId, outsider, "Bonjour").andExpect(status().isForbidden());
    }

    @Test
    void driverAndConfirmedPassengerCanReadAndWriteDiscussion() throws Exception {
        // Arrange
        TripTestData data = new TripTestData(jdbc, users, jwtService);
        Member driver = data.member();
        Member passenger = data.member();
        long tripId = data.trip(driver, TripStatus.OPEN);
        data.confirm(tripId, passenger);

        // Act & Assert
        send(tripId, driver, "Bonjour").andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderId").value(driver.id()));
        list(tripId, passenger).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("Bonjour"));
        send(tripId, passenger, "Merci").andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderId").value(passenger.id()));
        list(tripId, driver).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].content").value("Merci"));
    }

    private ResultActions list(long tripId, Member member) throws Exception {
        return mockMvc.perform(get("/api/trips/{tripId}/messages", tripId)
                .header(HttpHeaders.AUTHORIZATION, member.authorization()));
    }

    private ResultActions send(long tripId, Member member, String content) throws Exception {
        return mockMvc.perform(post("/api/trips/{tripId}/messages", tripId)
                .header(HttpHeaders.AUTHORIZATION, member.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"%s\"}".formatted(content)));
    }

    @Test
    void chatMessagesRequireAuthentication() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/api/trips/1/messages"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownTripReturnsNotFoundForChatMessages() throws Exception {
        // Arrange
        String token = registerAndLogin("chat-not-found-" + UUID.randomUUID() + "@test.poolup.fr");

        // Act & Assert
        mockMvc.perform(get("/api/trips/999999/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void sendingChatMessageOnUnknownTripFailsWithNotFound() throws Exception {
        // Arrange
        String token = registerAndLogin("chat-send-" + UUID.randomUUID() + "@test.poolup.fr");

        // Act & Assert
        mockMvc.perform(post("/api/trips/999999/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Bonjour\"}"))
                .andExpect(status().isNotFound());
    }

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"motdepasse123","firstName":"Chat","lastName":"User"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        ResultActions login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"motdepasse123"}
                        """.formatted(email)));

        login.andExpect(status().isOk());
        return JsonPath.read(login.andReturn().getResponse().getContentAsString(), "$.token");
    }
}
