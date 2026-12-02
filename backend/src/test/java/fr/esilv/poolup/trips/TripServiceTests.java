package fr.esilv.poolup.trips;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

import jakarta.validation.Validation;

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
import fr.esilv.poolup.cities.CityRepository;
import fr.esilv.poolup.common.ApiException;
import fr.esilv.poolup.users.User;
import fr.esilv.poolup.users.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceTests {
    private static final long TRIP_ID = 10L;
    private static final long DRIVER_ID = 20L;
    private static final long DEPARTURE_ID = 1L;
    private static final long ARRIVAL_ID = 2L;
    private static final BigDecimal PRICE = new BigDecimal("15.00");

    @Mock TripRepository trips;
    @Mock CityRepository cities;
    @Mock UserRepository users;
    @Mock City departure;
    @Mock City arrival;
    @InjectMocks TripService service;

    @Test
    void publishesValidTripWithAllSeatsAvailable() {
        // Arrange
        when(users.findById(DRIVER_ID)).thenReturn(Optional.of(driver()));
        stubCities();
        when(trips.save(any(Trip.class))).thenAnswer(call -> call.getArgument(0));
        TripRequest request = request(ARRIVAL_ID, 3);

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request)).isEmpty();
        }
        // Act
        TripResponse response = service.publish(DRIVER_ID, request);

        // Assert
        assertThat(response.status()).isEqualTo(TripStatus.OPEN);
        assertThat(response.seatsTotal()).isEqualTo(3);
        assertThat(response.seatsAvailable()).isEqualTo(3);
        assertThat(response.departureAt()).isEqualTo(request.departureAt());
        assertThat(response.pricePerSeat()).isEqualByComparingTo(PRICE);
    }

    @Test
    void rejectsIdenticalCitiesBeforeSaving() {
        // Arrange
        when(users.findById(DRIVER_ID)).thenReturn(Optional.of(driver()));

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.publish(DRIVER_ID, request(DEPARTURE_ID, 3)))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        // Assert
        verifyNoInteractions(cities, trips);
    }

    @Test
    void rejectsAnUnknownCityBeforeSaving() {
        // Arrange
        when(users.findById(DRIVER_ID)).thenReturn(Optional.of(driver()));
        when(cities.findById(DEPARTURE_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.publish(DRIVER_ID, request(ARRIVAL_ID, 3)))
                .withMessage("Ville inconnue : " + DEPARTURE_ID + ".")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        // Assert
        verifyNoInteractions(trips);
    }

    static Stream<Arguments> invalidPublicationFields() {
        Instant future = Instant.now().plusSeconds(3600);
        return Stream.of(
                Arguments.of(future.minusSeconds(7200), 3, PRICE, "departureAt"),
                Arguments.of(future, 0, PRICE, "seatsTotal"),
                Arguments.of(future, 9, PRICE, "seatsTotal"),
                Arguments.of(future, 3, BigDecimal.ZERO, "pricePerSeat"),
                Arguments.of(future, 3, PRICE.negate(), "pricePerSeat"));
    }

    @ParameterizedTest
    @MethodSource("invalidPublicationFields")
    void validatesPublicationRequestWithoutSpring(Instant date, int seats, BigDecimal price, String invalidField) {
        // Arrange
        // The controller applies these Bean Validation constraints before invoking TripService.
        TripRequest request = new TripRequest(DEPARTURE_ID, ARRIVAL_ID, "Gare", date, seats, price, null);
        // Act & Assert
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactly(invalidField);
        }
    }

    @Test
    void refusesToRemoveBookedSeats() {
        // Arrange
        Trip trip = tripWithTwoSeatsBooked();

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.update(TRIP_ID, DRIVER_ID, request(ARRIVAL_ID, 1)))
                .withMessageContaining("2 place(s) sont déjà réservées")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        // Assert
        assertThat(trip.getSeatsTotal()).isEqualTo(3);
        assertThat(trip.getSeatsBooked()).isEqualTo(2);
        verifyNoInteractions(cities);
    }

    @Test
    void canReduceCapacityToExactlyTheNumberOfBookedSeats() {
        // Arrange
        tripWithTwoSeatsBooked();
        stubCities();

        // Act
        TripResponse response = service.update(TRIP_ID, DRIVER_ID, request(ARRIVAL_ID, 2));

        // Assert
        assertThat(response.seatsTotal()).isEqualTo(2);
        assertThat(response.seatsBooked()).isEqualTo(2);
        assertThat(response.seatsAvailable()).isZero();
        assertThat(response.status()).isEqualTo(TripStatus.FULL);
    }

    @Test
    void onlyTheOwnerCanModifyTheTrip() {
        // Arrange
        Trip trip = tripWithTwoSeatsBooked();

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.update(TRIP_ID, DRIVER_ID + 1, request(ARRIVAL_ID, 2)))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        // Assert
        assertThat(trip.getSeatsTotal()).isEqualTo(3);
        verifyNoInteractions(cities);
    }

    @Test
    void cancellingTripCancelsConfirmedBookingsAndFreesEverySeat() {
        // Arrange
        Trip trip = tripWithTwoSeatsBooked();

        // Act
        TripResponse response = service.cancel(TRIP_ID, DRIVER_ID);

        // Assert
        var order = inOrder(trips);
        order.verify(trips).findByIdForUpdate(TRIP_ID);
        order.verify(trips).cancelConfirmedBookings(TRIP_ID);
        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(response.status()).isEqualTo(TripStatus.CANCELLED);
        assertThat(response.seatsAvailable()).isEqualTo(3);
    }

    @Test
    void nonOwnerCannotCancelTripOrItsBookings() {
        // Arrange
        Trip trip = tripWithTwoSeatsBooked();

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.cancel(TRIP_ID, DRIVER_ID + 1))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        // Assert
        verify(trips, never()).cancelConfirmedBookings(TRIP_ID);
        assertThat(trip.getStatus()).isEqualTo(TripStatus.OPEN);
    }

    private Trip tripWithTwoSeatsBooked() {
        Trip trip = new Trip(driver(), departure, arrival, "Gare", Instant.now().plusSeconds(3600), 3, PRICE, null);
        ReflectionTestUtils.setField(trip, "id", TRIP_ID);
        ReflectionTestUtils.setField(trip, "seatsAvailable", 1);
        when(trips.findByIdForUpdate(TRIP_ID)).thenReturn(Optional.of(trip));
        return trip;
    }

    private void stubCities() {
        when(cities.findById(DEPARTURE_ID)).thenReturn(Optional.of(departure));
        when(cities.findById(ARRIVAL_ID)).thenReturn(Optional.of(arrival));
    }

    private static TripRequest request(long arrivalId, int seats) {
        return new TripRequest(DEPARTURE_ID, arrivalId, "Gare", Instant.now().plusSeconds(3600), seats, PRICE, null);
    }

    private static User driver() {
        User user = new User("driver@example.invalid", "unused", "Test", "Driver");
        user.setId(DRIVER_ID);
        return user;
    }
}
