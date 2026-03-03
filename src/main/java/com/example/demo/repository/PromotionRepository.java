package com.example.demo.repository;

import com.example.demo.model.Promotion;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PromotionRepository extends JpaRepository<Promotion, Long> {
    Optional<Promotion> findByCode(String code);

    List<Promotion> findByCreatedBy(User user);

    List<Promotion> findByCreatedByRole(User.Role role);

    // For Users to see available promotions
    // Global (Admin) or for specific homestay
    List<Promotion> findByHomestayIdOrCreatedByRole(Long homestayId, User.Role role);
}
