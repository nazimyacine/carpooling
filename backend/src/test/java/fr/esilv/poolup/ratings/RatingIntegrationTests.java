package fr.esilv.poolup.ratings;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
class RatingIntegrationTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserRepository users;
    @Autowired
    private JwtService jwtService;

    private TripTestData data;
    private Member driver;
    private Member passenger;

    @BeforeEach
    void setUp() {
        data = new TripTestData(jdbc, users, jwtService);
        driver = data.member();
        passenger = data.member();
    }

    @ParameterizedTest
    @EnumSource(value = TripStatus.class, names = {"OPEN", "FULL", "CANCELLED"})
    void ratingRequiresCompletedTrip(TripStatus tripStatus) throws Exception {
        // Arrange
        long tripId = data.trip(driver, tripStatus);
        data.confirm(tripId, passenger);
        // Act & Assert
        rate(tripId, passenger, driver).andExpect(status().isConflict());
    }

    @Test
    void ratingRequiresHavingTravelledTogether() throws Exception {
        // Arrange
        long tripId = completedTrip();
        Member outsider = data.member();
        Member otherPassenger = data.member();
        data.confirm(tripId, otherPassenger);

        // Act & Assert
        rate(tripId, outsider, driver).andExpect(status().isForbidden());
        rate(tripId, driver, outsider).andExpect(status().isForbidden());
        rate(tripId, passenger, otherPassenger).andExpect(status().isForbidden());
    }

    @Test
    void cannotRateYourself() throws Exception {
        // Act & Assert
        rate(completedTrip(), passenger, passenger).andExpect(status().isConflict());
    }

    @Test
    void cannotRateSamePersonTwiceForSameTrip() throws Exception {
        // Arrange
        long tripId = completedTrip();
        // Act & Assert
        rate(tripId, passenger, driver).andExpect(status().isCreated());
        rate(tripId, passenger, driver).andExpect(status().isConflict());
    }

    @Test
    void driverAndConfirmedPassengerCanRateEachOther() throws Exception {
        // Arrange
        long tripId = completedTrip();
        // Act & Assert
        rate(tripId, passenger, driver).andExpect(status().isCreated())
                .andExpect(jsonPath("$.raterId").value(passenger.id()))
                .andExpect(jsonPath("$.ratedId").value(driver.id()));
        rate(tripId, driver, passenger).andExpect(status().isCreated())
                .andExpect(jsonPath("$.raterId").value(driver.id()))
                .andExpect(jsonPath("$.ratedId").value(passenger.id()));
        mockMvc.perform(get("/api/users/{id}/ratings", driver.id())
                        .header(HttpHeaders.AUTHORIZATION, passenger.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRatings").value(1))
                .andExpect(jsonPath("$.averageScore").value(5.0));
    }

    @Test
    void driverListsOnlyConfirmedPassengersTheyHaveNotRatedYet() throws Exception {
        // Arrange
        long tripId = completedTrip();
        Member alreadyRated = data.member();
        data.confirm(tripId, alreadyRated);
        rate(tripId, driver, alreadyRated).andExpect(status().isCreated());
        Member cancelled = data.member();
        jdbc.update("""
                INSERT INTO bookings (trip_id, passenger_id, seats, status, cancelled_at)
                VALUES (?, ?, 1, 'CANCELLED', CURRENT_TIMESTAMP)
                """, tripId, cancelled.id());

        // Act & Assert
        candidates(tripId, driver).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(passenger.id()))
                .andExpect(jsonPath("$[0].firstName").value("Test"))
                .andExpect(jsonPath("$[0].lastNameInitial").value("M"))
                .andExpect(jsonPath("$[0].email").doesNotExist());
        rate(tripId, driver, passenger).andExpect(status().isCreated());
        candidates(tripId, driver).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void onlyDriverOfCompletedTripCanListRatingCandidates() throws Exception {
        // Arrange
        long tripId = completedTrip();
        // Act & Assert
        mockMvc.perform(get("/api/trips/{tripId}/rating-candidates", tripId))
                .andExpect(status().isUnauthorized());
        candidates(tripId, passenger).andExpect(status().isForbidden());
        candidates(data.trip(driver, TripStatus.OPEN), driver).andExpect(status().isConflict());
        candidates(999999, driver).andExpect(status().isNotFound());
    }

    private ResultActions candidates(long tripId, Member member) throws Exception {
        return mockMvc.perform(get("/api/trips/{tripId}/rating-candidates", tripId)
                .header(HttpHeaders.AUTHORIZATION, member.authorization()));
    }

    private long completedTrip() {
        long tripId = data.trip(driver, TripStatus.COMPLETED);
        data.confirm(tripId, passenger);
        return tripId;
    }

    private ResultActions rate(long tripId, Member rater, Member rated) throws Exception {
        return mockMvc.perform(post("/api/trips/{tripId}/ratings", tripId)
                .header(HttpHeaders.AUTHORIZATION, rater.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":5,\"ratedUserId\":%d}".formatted(rated.id())));
    }

    @Test
    void ratingCreationRequiresAuthentication() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/trips/1/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":5,\"ratedUserId\":2}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownTripReturnsNotFoundWhenCreatingRating() throws Exception {
        // Arrange
        String token = registerAndLogin("rating-unknown-" + UUID.randomUUID() + "@test.poolup.fr");

        // Act & Assert
        mockMvc.perform(post("/api/trips/999999/ratings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score\":4,\"ratedUserId\":2}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void userRatingsSummaryReturnsZeroesForUnknownUser() throws Exception {
        // Arrange
        String token = registerAndLogin("rating-summary-" + UUID.randomUUID() + "@test.poolup.fr");

        // Act & Assert
        mockMvc.perform(get("/api/users/999999/ratings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(999999))
                .andExpect(jsonPath("$.totalRatings").value(0))
                .andExpect(jsonPath("$.averageScore").value(0.0));
    }

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"motdepasse123","firstName":"Rating","lastName":"User"}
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
