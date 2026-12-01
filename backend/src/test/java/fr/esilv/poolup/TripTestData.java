package fr.esilv.poolup;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

import fr.esilv.poolup.auth.JwtService;
import fr.esilv.poolup.trips.TripStatus;
import fr.esilv.poolup.users.User;
import fr.esilv.poolup.users.UserRepository;

public record TripTestData(JdbcTemplate jdbc, UserRepository users, JwtService jwtService) {

    public Member member() {
        User user = users.save(new User(UUID.randomUUID() + "@test.poolup.fr", "not-used", "Test", "Member"));
        return new Member(user.getId(), "Bearer " + jwtService.issue(user).getTokenValue());
    }

    public long trip(Member driver, TripStatus status) {
        String offset = status == TripStatus.COMPLETED ? "-1 day" : "1 day";
        return jdbc.queryForObject("""
                INSERT INTO trips (driver_id, departure_city_id, arrival_city_id, meeting_point, departure_at,
                                   seats_total, seats_available, price_per_seat, status)
                VALUES (?, (SELECT id FROM cities WHERE name = 'Paris'), (SELECT id FROM cities WHERE name = 'Lille'),
                        'Gare du Nord', now() + CAST(? AS interval), 3, 3, 15, ?)
                RETURNING id
                """, Long.class, driver.id(), offset, status.name());
    }

    public void confirm(long tripId, Member passenger) {
        jdbc.update("INSERT INTO bookings (trip_id, passenger_id, seats) VALUES (?, ?, 1)", tripId, passenger.id());
        jdbc.update("UPDATE trips SET seats_available = seats_available - 1 WHERE id = ?", tripId);
    }

    public record Member(long id, String authorization) { }
}
