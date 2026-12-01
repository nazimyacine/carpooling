package fr.esilv.poolup.ratings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RatingRepository extends JpaRepository<Rating, Long> {

    boolean existsByTripIdAndRaterIdAndRatedId(Long tripId, Long raterId, Long ratedId);

    List<Rating> findByTripIdOrderByCreatedAtDesc(Long tripId);

    @Query("""
            select new fr.esilv.poolup.ratings.RatingCandidateResponse(p.id, p.firstName, substring(p.lastName, 1, 1))
            from Booking b join b.passenger p
            where b.trip.id = :tripId
              and b.status = fr.esilv.poolup.bookings.BookingStatus.CONFIRMED
              and p.id <> :driverId
              and not exists (
                  select r.id from Rating r
                  where r.trip.id = :tripId and r.rater.id = :driverId and r.rated.id = p.id
              )
            order by p.firstName, p.lastName, p.id
            """)
    List<RatingCandidateResponse> findDriverRatingCandidates(@Param("tripId") Long tripId,
            @Param("driverId") Long driverId);

    List<Rating> findByRatedIdOrderByCreatedAtDesc(Long ratedId);

    Optional<Rating> findByTripIdAndRaterIdAndRatedId(Long tripId, Long raterId, Long ratedId);

    @Query("select count(r.id) from Rating r where r.rated.id = :userId")
    long countByRatedId(@Param("userId") Long userId);

    @Query("select avg(r.score) from Rating r where r.rated.id = :userId")
    Double averageByRatedId(@Param("userId") Long userId);
}
