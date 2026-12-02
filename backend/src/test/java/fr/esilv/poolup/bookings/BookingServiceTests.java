package fr.esilv.poolup.bookings;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import fr.esilv.poolup.cities.City;
import fr.esilv.poolup.common.ApiException;
import fr.esilv.poolup.trips.Trip;
import fr.esilv.poolup.trips.TripRepository;
import fr.esilv.poolup.trips.TripStatus;
import fr.esilv.poolup.users.User;
import fr.esilv.poolup.users.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTests {
    private static final long TRIP_ID = 10L;
    private static final long DRIVER_ID = 20L;
    private static final long PASSENGER_ID = 21L;
    private static final long BOOKING_ID = 30L;

    @Mock BookingRepository bookings;
    @Mock TripRepository trips;
    @Mock UserRepository users;
    @InjectMocks BookingService service;

    @Test
    void driverCannotBookOwnTrip() {
        // Arrange
        when(trips.findById(TRIP_ID)).thenReturn(Optional.of(trip(TripStatus.OPEN, true, 1)));

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.book(TRIP_ID, DRIVER_ID, 1))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        // Assert
        verifyNoInteractions(bookings, users);
    }

    static Stream<Arguments> unavailableTrips() {
        return Stream.of(
                Arguments.of(TripStatus.FULL, true, 0, "Ce trajet est complet."),
                Arguments.of(TripStatus.CANCELLED, true, 1, "Ce trajet a été annulé."),
                Arguments.of(TripStatus.OPEN, false, 1, "Ce trajet est déjà parti."),
                Arguments.of(TripStatus.OPEN, true, 1, "Il ne reste que 1 place(s) sur ce trajet."));
    }

    @ParameterizedTest
    @MethodSource("unavailableTrips")
    void unavailableTripIsRejectedBeforeTakingSeats(TripStatus status, boolean future, int available, String message) {
        // Arrange
        when(trips.findById(TRIP_ID)).thenReturn(Optional.of(trip(status, future, available)));

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.book(TRIP_ID, PASSENGER_ID, 2))
                .withMessage(message)
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        // Assert
        verifyNoInteractions(bookings, users);
    }

    @Test
    void zeroRowsFromAtomicUpdateReturnsConflictWithoutSaving() {
        // Arrange
        when(trips.findById(TRIP_ID)).thenReturn(Optional.of(trip(TripStatus.OPEN, true, 1)));
        when(bookings.takeSeats(TRIP_ID, PASSENGER_ID, 1)).thenReturn(0);

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.book(TRIP_ID, PASSENGER_ID, 1))
                .withMessage("Plus assez de places disponibles sur ce trajet.")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        // Assert
        var order = inOrder(bookings);
        order.verify(bookings).existsByTripIdAndPassengerIdAndStatus(TRIP_ID, PASSENGER_ID, BookingStatus.CONFIRMED);
        order.verify(bookings).takeSeats(TRIP_ID, PASSENGER_ID, 1);
        verifyNoMoreInteractions(bookings);
        verifyNoInteractions(users);
    }

    @Test
    void bookingLastSeatReloadsFullTripAfterAtomicUpdate() {
        // Arrange
        Trip open = trip(TripStatus.OPEN, true, 1);
        User passenger = user(PASSENGER_ID);
        when(trips.findById(TRIP_ID)).thenReturn(Optional.of(open));
        when(bookings.takeSeats(TRIP_ID, PASSENGER_ID, 1)).thenReturn(1);
        when(trips.getReferenceById(TRIP_ID)).thenReturn(open);
        when(users.getReferenceById(PASSENGER_ID)).thenReturn(passenger);
        when(bookings.saveAndFlush(any(Booking.class))).thenAnswer(call -> {
            Booking booking = call.getArgument(0);
            ReflectionTestUtils.setField(booking, "id", BOOKING_ID);
            return booking;
        });
        // The repository performs the SQL transition; its post-update snapshot is returned to the caller.
        when(bookings.findWithTripById(BOOKING_ID))
                .thenReturn(Optional.of(booking(trip(TripStatus.FULL, true, 0), BookingStatus.CONFIRMED)));

        // Act
        BookingResponse response = service.book(TRIP_ID, PASSENGER_ID, 1);

        // Assert
        var order = inOrder(bookings);
        order.verify(bookings).takeSeats(TRIP_ID, PASSENGER_ID, 1);
        order.verify(bookings).saveAndFlush(any(Booking.class));
        order.verify(bookings).findWithTripById(BOOKING_ID);
        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.trip().status()).isEqualTo(TripStatus.FULL);
        assertThat(response.trip().seatsAvailable()).isZero();
    }

    @Test
    void cancellingBookingReleasesSeatAndReloadsOpenTrip() {
        // Arrange
        Trip full = trip(TripStatus.FULL, true, 0);
        when(bookings.findById(BOOKING_ID)).thenReturn(Optional.of(booking(full, BookingStatus.CONFIRMED)));
        when(trips.findByIdForUpdate(TRIP_ID)).thenReturn(Optional.of(full));
        when(bookings.cancelIfConfirmed(BOOKING_ID)).thenReturn(1);
        when(bookings.findWithTripById(BOOKING_ID))
                .thenReturn(Optional.of(booking(trip(TripStatus.OPEN, true, 1), BookingStatus.CANCELLED)));

        // Act
        BookingResponse response = service.cancel(BOOKING_ID, PASSENGER_ID);

        // Assert
        var order = inOrder(trips, bookings);
        order.verify(trips).findByIdForUpdate(TRIP_ID);
        order.verify(bookings).cancelIfConfirmed(BOOKING_ID);
        order.verify(bookings).releaseSeats(TRIP_ID, 1);
        order.verify(bookings).findWithTripById(BOOKING_ID);
        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(response.trip().status()).isEqualTo(TripStatus.OPEN);
        assertThat(response.trip().seatsAvailable()).isEqualTo(1);
    }

    private static Trip trip(TripStatus status, boolean future, int available) {
        Instant departure = Instant.now().plusSeconds(future ? 3600 : -3600);
        Trip trip = new Trip(user(DRIVER_ID), mock(City.class), mock(City.class),
                "Gare", departure, 1, BigDecimal.TEN, null);
        ReflectionTestUtils.setField(trip, "id", TRIP_ID);
        ReflectionTestUtils.setField(trip, "status", status);
        ReflectionTestUtils.setField(trip, "seatsAvailable", available);
        return trip;
    }

    private static Booking booking(Trip trip, BookingStatus status) {
        Booking booking = new Booking(trip, user(PASSENGER_ID), 1);
        ReflectionTestUtils.setField(booking, "id", BOOKING_ID);
        ReflectionTestUtils.setField(booking, "status", status);
        return booking;
    }

    private static User user(long id) {
        User user = new User("test@example.invalid", "unused", "Test", "Member");
        user.setId(id);
        return user;
    }
}
