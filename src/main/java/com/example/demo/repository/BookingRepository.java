package com.example.demo.repository;

import com.example.demo.model.Booking;
import com.example.demo.model.Booking.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
       Optional<Booking> findByBookingCode(String bookingCode);

       Optional<Booking> findTopByOrderByIdDesc(); // Lấy booking mới nhất để tạo mã tự động tăng

       List<Booking> findByStatus(BookingStatus status);

       List<Booking> findByCustomer(com.example.demo.model.Customer customer);

       List<Booking> findByCustomerId(Long customerId);

       List<Booking> findByHomestayId(Long homestayId);

       @Query("SELECT b FROM Booking b WHERE b.homestay.id = :homestayId AND " +
                     "(b.checkInDate < :checkOut AND b.checkOutDate > :checkIn) AND " +
                     "b.status NOT IN (:excludedStatuses)")
       List<Booking> findConflictingBookings(@Param("homestayId") Long homestayId,
                     @Param("checkIn") LocalDate checkIn,
                     @Param("checkOut") LocalDate checkOut,
                     @Param("excludedStatuses") List<BookingStatus> excludedStatuses);

       @Query("SELECT b FROM Booking b WHERE b.room.id = :roomId AND " +
                     "(b.checkInDate < :checkOut AND b.checkOutDate > :checkIn) AND " +
                     "b.status NOT IN (:excludedStatuses)")
       List<Booking> findConflictingBookingsByRoom(@Param("roomId") Long roomId,
                     @Param("checkIn") LocalDate checkIn,
                     @Param("checkOut") LocalDate checkOut,
                     @Param("excludedStatuses") List<BookingStatus> excludedStatuses);

       @Query(value = "SELECT * FROM bookings WHERE id = :id", nativeQuery = true)
       Optional<Booking> findByIdIgnoreSoftDelete(@Param("id") Long id);

       @org.springframework.data.jpa.repository.Modifying
       @org.springframework.transaction.annotation.Transactional
       @org.springframework.data.jpa.repository.Query(value = "DELETE FROM bookings WHERE id = :id", nativeQuery = true)
       void hardDeleteById(@org.springframework.data.repository.query.Param("id") Long id);
}
