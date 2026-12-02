package fr.esilv.poolup;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The demo data must respect the business rules, otherwise the demo would show impossible states.
 */
@SpringBootTest
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
class DemoDataTests {

    private static final String DEMO_USERS = "SELECT id FROM users WHERE email LIKE '%@demo.poolup.fr'";

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void demoDataIsLoadedWithTheDemoProfile() {
        // Assert
        assertThat(count("SELECT COUNT(*) FROM users WHERE email LIKE '%@demo.poolup.fr'")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM trips")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM bookings")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM messages")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM ratings")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM reports")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")).isGreaterThan(0);
        assertThat(count("SELECT COUNT(*) FROM users WHERE status = 'SUSPENDED'")).isGreaterThan(0);
    }

    @Test
    void demoPasswordMatchesTheStoredHashes() {
        // Arrange
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        // Act
        List<String> hashes = jdbcTemplate.queryForList(
                "SELECT password_hash FROM users WHERE id IN (" + DEMO_USERS + ")", String.class);
        // Assert
        assertThat(hashes).allSatisfy(hash -> assertThat(encoder.matches("demo1234", hash)).isTrue());
    }

    @Test
    void seatCountersMatchConfirmedBookings() {
        // Assert
        // Rule 1: seats_available = seats_total - confirmed seats, FULL exactly when no seat is left.
        assertThat(count("""
                SELECT COUNT(*) FROM trips t
                WHERE t.status <> 'CANCELLED'
                  AND t.seats_available <> t.seats_total - COALESCE((SELECT SUM(b.seats) FROM bookings b
                        WHERE b.trip_id = t.id AND b.status = 'CONFIRMED'), 0)
                """)).isZero();
        assertThat(count("SELECT COUNT(*) FROM trips WHERE status = 'OPEN' AND seats_available = 0")).isZero();
        assertThat(count("SELECT COUNT(*) FROM trips WHERE status = 'FULL' AND seats_available <> 0")).isZero();
    }

    @Test
    void tripStatusesMatchDepartureDates() {
        // Assert
        assertThat(count("""
                SELECT COUNT(*) FROM trips
                WHERE status IN ('OPEN', 'FULL') AND departure_at <= CURRENT_TIMESTAMP
                """)).isZero();
        assertThat(count("""
                SELECT COUNT(*) FROM trips
                WHERE status = 'COMPLETED' AND departure_at > CURRENT_TIMESTAMP
                """)).isZero();
    }

    @Test
    void bookingsRespectBookingRules() {
        // Assert
        // Rule 2: nobody books their own trip. Rule 6: a cancelled trip has no confirmed booking.
        assertThat(count("""
                SELECT COUNT(*) FROM bookings b JOIN trips t ON t.id = b.trip_id
                WHERE b.passenger_id = t.driver_id
                """)).isZero();
        assertThat(count("""
                SELECT COUNT(*) FROM bookings b JOIN trips t ON t.id = b.trip_id
                WHERE t.status = 'CANCELLED' AND b.status = 'CONFIRMED'
                """)).isZero();
        assertThat(count("""
                SELECT COUNT(*) FROM bookings
                WHERE (status = 'CANCELLED') <> (cancelled_at IS NOT NULL)
                """)).isZero();
    }

    @Test
    void messagesAreWrittenByTripParticipants() {
        // Assert
        // Rule 5: only the driver and confirmed passengers take part in a trip discussion.
        assertThat(count("""
                SELECT COUNT(*) FROM messages m JOIN trips t ON t.id = m.trip_id
                WHERE m.sender_id <> t.driver_id
                  AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.trip_id = m.trip_id
                        AND b.passenger_id = m.sender_id AND b.status = 'CONFIRMED')
                """)).isZero();
    }

    @Test
    void ratingsAreOnlyBetweenPeopleWhoTravelledTogether() {
        // Assert
        // Rule 7: completed trip, between the driver and a confirmed passenger, in either direction.
        assertThat(count("""
                SELECT COUNT(*) FROM ratings r JOIN trips t ON t.id = r.trip_id
                WHERE t.status <> 'COMPLETED'
                   OR NOT (
                        (r.rated_id = t.driver_id AND EXISTS (SELECT 1 FROM bookings b
                            WHERE b.trip_id = t.id AND b.passenger_id = r.rater_id AND b.status = 'CONFIRMED'))
                     OR (r.rater_id = t.driver_id AND EXISTS (SELECT 1 FROM bookings b
                            WHERE b.trip_id = t.id AND b.passenger_id = r.rated_id AND b.status = 'CONFIRMED')))
                """)).isZero();
    }

    @Test
    void teamAccountsSupportTheDefenseScenario() {
        // Assert
        // The four team members and the admin can sign in with the demo password
        assertThat(jdbcTemplate.queryForList("""
                SELECT first_name || ' ' || last_name || ' ' || role FROM users
                WHERE email IN ('nazim@demo.poolup.fr', 'hela@demo.poolup.fr', 'baptiste@demo.poolup.fr',
                                'etienne@demo.poolup.fr', 'admin@demo.poolup.fr')
                  AND status = 'ACTIVE'
                """, String.class)).containsExactlyInAnyOrder("Nazim Bougadoum USER", "Hela Mouakhar USER",
                "Baptiste Marseille USER", "Etienne Padelo USER", "Admin PoolUp ADMIN");

        // Live chat: Nazim drives an upcoming trip booked by Hela, whose discussion already has messages
        assertThat(count("""
                SELECT COUNT(*) FROM trips t
                JOIN bookings b ON b.trip_id = t.id AND b.status = 'CONFIRMED'
                WHERE t.driver_id = (SELECT id FROM users WHERE email = 'nazim@demo.poolup.fr')
                  AND b.passenger_id = (SELECT id FROM users WHERE email = 'hela@demo.poolup.fr')
                  AND t.status = 'OPEN' AND t.departure_at > CURRENT_TIMESTAMP
                  AND EXISTS (SELECT 1 FROM messages m WHERE m.trip_id = t.id)
                """)).isPositive();

        // Ratings: on a completed trip driven by Nazim, Baptiste travelled with him and is not rated yet
        assertThat(count("""
                SELECT COUNT(*) FROM trips t
                JOIN bookings b ON b.trip_id = t.id AND b.status = 'CONFIRMED'
                WHERE t.driver_id = (SELECT id FROM users WHERE email = 'nazim@demo.poolup.fr')
                  AND b.passenger_id = (SELECT id FROM users WHERE email = 'baptiste@demo.poolup.fr')
                  AND t.status = 'COMPLETED'
                  AND NOT EXISTS (SELECT 1 FROM ratings r WHERE r.trip_id = t.id
                        AND r.rater_id = t.driver_id AND r.rated_id = b.passenger_id)
                """)).isPositive();
    }

    @Test
    void reloadingTheScriptDoesNotDuplicateData() throws Exception {
        // Arrange
        Map<String, Object> before = tableCounts();
        String sql = new ClassPathResource("db/demo/R__demo_data.sql").getContentAsString(StandardCharsets.UTF_8);
        // Act
        // Same conditions as Flyway: the whole script in one transaction (its temp tables are dropped on commit).
        try (Connection connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute(sql);
            connection.commit();
        }
        // Assert
        assertThat(tableCounts()).isEqualTo(before);
    }

    private Map<String, Object> tableCounts() {
        return jdbcTemplate.queryForMap("""
                SELECT (SELECT COUNT(*) FROM users) AS users, (SELECT COUNT(*) FROM trips) AS trips,
                       (SELECT COUNT(*) FROM bookings) AS bookings, (SELECT COUNT(*) FROM messages) AS messages,
                       (SELECT COUNT(*) FROM ratings) AS ratings, (SELECT COUNT(*) FROM reports) AS reports
                """);
    }

    private long count(String sql) {
        return jdbcTemplate.queryForObject(sql, Long.class);
    }
}
