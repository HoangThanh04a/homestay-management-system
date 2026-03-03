package com.example.demo.repository;

import com.example.demo.model.Homestay;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HomestayRepository extends JpaRepository<Homestay, Long> {
    List<Homestay> findByHost(User host);
    List<Homestay> findByStatus(Homestay.HomestayStatus status);
    List<Homestay> findByVerificationStatus(Homestay.VerificationStatus status);
    List<Homestay> findByIsFeaturedTrue();
    List<Homestay> findByCity(String city);
    List<Homestay> findByStatusAndVerificationStatus(
            Homestay.HomestayStatus status, 
            Homestay.VerificationStatus verificationStatus
    );
    
    @Query("SELECT h FROM Homestay h WHERE h.city LIKE %:city% OR h.district LIKE %:district%")
    List<Homestay> searchByLocation(@Param("city") String city, @Param("district") String district);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "DELETE FROM homestays WHERE id = :id", nativeQuery = true)
    void hardDeleteById(@Param("id") Long id);
}

