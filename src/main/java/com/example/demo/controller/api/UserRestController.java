package com.example.demo.controller.api;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/user") // Mapping matches SecurityConfig hasRole('USER')
public class UserRestController {

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AmenityRepository amenityRepository;

    // ========== HOMESTAYS (Read Only) ==========
    @GetMapping("/homestays")
    public List<Homestay> getVerifiedHomestays() {
        return homestayRepository.findByVerificationStatus(Homestay.VerificationStatus.VERIFIED);
    }

    @GetMapping("/homestays/{id}")
    public Homestay getHomestayDetail(@PathVariable Long id) {
        return homestayRepository.findById(id)
                .filter(h -> h.getVerificationStatus() == Homestay.VerificationStatus.VERIFIED)
                .orElseThrow(() -> new RuntimeException("Homestay not found or not verified"));
    }

    // ========== AMENITIES (Read Only) ==========
    @GetMapping("/amenities")
    public List<Amenity> getAllAmenities() {
        return amenityRepository.findAll();
    }

    // ========== USER PROFILE (Read Only) ==========
    @GetMapping("/profile")
    public User getMyProfile() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    // ========== BOOKINGS (Read Only) ==========
    // Note: Bookings currently link to Customer, not directly to User.
    // If we assume ROLE_USER identity matches Customer details (e.g., by email),
    // we could fetch them here. For now, following "Read Only" requirement on existing entities.
}
