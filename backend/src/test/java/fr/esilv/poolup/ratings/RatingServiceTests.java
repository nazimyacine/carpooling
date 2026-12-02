package fr.esilv.poolup.ratings;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import fr.esilv.poolup.bookings.BookingRepository;
import fr.esilv.poolup.bookings.BookingStatus;
import fr.esilv.poolup.common.ApiException;
import fr.esilv.poolup.trips.Trip;
import fr.esilv.poolup.trips.TripRepository;
import fr.esilv.poolup.trips.TripStatus;
import fr.esilv.poolup.users.User;
import fr.esilv.poolup.users.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RatingServiceTests {
    private static final long TRIP_ID = 10L;
    private static final long DRIVER_ID = 20L;
    private static final long PASSENGER_ID = 21L;
    private static final long OTHER_ID = 22L;

    @Mock RatingRepository ratings;
    @Mock TripRepository trips;
    @Mock BookingRepository bookings;
    @Mock UserRepository users;
    @Mock Trip trip;
    @InjectMocks RatingService service;

    @ParameterizedTest
    @EnumSource(value = TripStatus.class, names = "COMPLETED", mode = EnumSource.Mode.EXCLUDE)
    void onlyCompletedTripsCanBeRated(TripStatus status) {
        // Arrange
        stubStatus(status);

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.createRating(TRIP_ID, PASSENGER_ID, request(DRIVER_ID)))
                .withMessageContaining("trajet terminé")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        // Assert
        verifyNoInteractions(users, bookings, ratings);
    }

    @ParameterizedTest
    @CsvSource({"20, 22", "22, 20"})
    void rejectsRatingsBetweenDriverAndUnconfirmedUser(long raterId, long ratedId) {
        // Arrange
        completedTripWithDriver();
        stubUser(raterId);
        stubUser(ratedId);

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.createRating(TRIP_ID, raterId, request(ratedId)))
                .withMessageContaining("n'avez pas voyagé")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        // Assert
        verify(bookings).existsByTripIdAndPassengerIdAndStatus(TRIP_ID, OTHER_ID, BookingStatus.CONFIRMED);
        verify(ratings, never()).saveAndFlush(any(Rating.class));
    }

    @Test
    void confirmedPassengerCannotRateAnotherPassenger() {
        // Arrange
        completedTripWithDriver();
        stubUser(PASSENGER_ID);
        stubUser(OTHER_ID);
        confirmed(PASSENGER_ID);

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.createRating(TRIP_ID, PASSENGER_ID, request(OTHER_ID)))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        // Assert
        verify(ratings, never()).saveAndFlush(any(Rating.class));
    }

    @Test
    void rejectsSelfRating() {
        // Arrange
        stubStatus(TripStatus.COMPLETED);
        stubUser(DRIVER_ID);

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.createRating(TRIP_ID, DRIVER_ID, request(DRIVER_ID)))
                .withMessageContaining("soi-même")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        // Assert
        verifyNoInteractions(ratings, bookings);
    }

    @Test
    void rejectsSecondRatingForSameTripAndPair() {
        // Arrange
        stubStatus(TripStatus.COMPLETED);
        stubUser(PASSENGER_ID);
        stubUser(DRIVER_ID);
        when(ratings.existsByTripIdAndRaterIdAndRatedId(TRIP_ID, PASSENGER_ID, DRIVER_ID)).thenReturn(true);

        // Act & Assert
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> service.createRating(TRIP_ID, PASSENGER_ID, request(DRIVER_ID)))
                .withMessageContaining("déjà noté")
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        // Assert
        verify(ratings, never()).saveAndFlush(any(Rating.class));
    }

    @ParameterizedTest
    @CsvSource({"20, 21", "21, 20"})
    void driverAndConfirmedPassengerCanRateEachOther(long raterId, long ratedId) {
        // Arrange
        completedTripWithDriver();
        stubUser(raterId);
        stubUser(ratedId);
        confirmed(PASSENGER_ID);
        when(ratings.saveAndFlush(any(Rating.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        RatingResponse response = service.createRating(TRIP_ID, raterId, request(ratedId));

        // Assert
        assertThat(response.tripId()).isEqualTo(TRIP_ID);
        assertThat(response.raterId()).isEqualTo(raterId);
        assertThat(response.ratedId()).isEqualTo(ratedId);
        assertThat(response.score()).isEqualTo(5);
        assertThat(response.comment()).isEqualTo("Très bon trajet");
    }

    private void stubStatus(TripStatus status) {
        when(trips.findById(TRIP_ID)).thenReturn(Optional.of(trip));
        when(trip.getStatus()).thenReturn(status);
    }

    private void completedTripWithDriver() {
        stubStatus(TripStatus.COMPLETED);
        when(trip.getId()).thenReturn(TRIP_ID);
        when(trip.getDriver()).thenReturn(user(DRIVER_ID));
    }

    private void stubUser(long id) {
        when(users.findById(id)).thenReturn(Optional.of(user(id)));
    }

    private void confirmed(long passengerId) {
        when(bookings.existsByTripIdAndPassengerIdAndStatus(eq(TRIP_ID), anyLong(), eq(BookingStatus.CONFIRMED)))
                .thenAnswer(call -> Long.valueOf(passengerId).equals(call.getArgument(1)));
    }

    private static RatingRequest request(long ratedId) {
        return new RatingRequest(5, "Très bon trajet", ratedId);
    }

    private static User user(long id) {
        User user = new User(id + "@example.invalid", "unused", "Test", "Member");
        user.setId(id);
        return user;
    }
}
