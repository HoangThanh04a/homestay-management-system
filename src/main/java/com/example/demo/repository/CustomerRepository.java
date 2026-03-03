package com.example.demo.repository;

import com.example.demo.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByIdCard(String idCard);
    List<Customer> findByIsVipTrue();
    boolean existsByIdCard(String idCard);
    List<Customer> findByEmail(String email);
}


