package com.example.demo.repository;

import com.example.demo.model.HostProfile;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HostProfileRepository extends JpaRepository<HostProfile, Long> {
    Optional<HostProfile> findByUser(User user);
    Optional<HostProfile> findByUserId(Long userId);
}

