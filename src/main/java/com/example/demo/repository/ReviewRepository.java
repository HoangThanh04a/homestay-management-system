package com.example.demo.repository;

import com.example.demo.model.Homestay;
import com.example.demo.model.Review;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByHomestay(Homestay homestay);

    List<Review> findByUser(User user);

    List<Review> findByHomestayAndRating(Homestay homestay, Integer rating);

    List<Review> findByIsReportedTrue();

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.homestay = :homestay")
    Double getAverageRatingByHomestay(@Param("homestay") Homestay homestay);

    @Query("SELECT COUNT(r) FROM Review r WHERE r.homestay = :homestay")
    Long countByHomestay(@Param("homestay") Homestay homestay);

    boolean existsByBookingId(Long bookingId);

    Optional<Review> findByBookingId(Long bookingId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "DELETE FROM reviews WHERE booking_id = :bookingId", nativeQuery = true)
    void hardDeleteByBookingId(@Param("bookingId") Long bookingId);
}
