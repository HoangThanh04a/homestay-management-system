package com.example.demo.controller.api;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminRestController {

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AmenityRepository amenityRepository;

    // ========== HOMESTAYS ==========
    @GetMapping("/homestays")
    public List<Homestay> getAllHomestays() {
        return homestayRepository.findAll();
    }

    @PostMapping("/homestays")
    public Homestay createHomestay(@Valid @RequestBody Homestay homestay) {
        return homestayRepository.save(homestay);
    }

    @PutMapping("/homestays/{id}")
    public ResponseEntity<Homestay> updateHomestay(@PathVariable Long id, @Valid @RequestBody Homestay homestayDetails) {
        return homestayRepository.findById(id)
                .map(homestay -> {
                    homestay.setName(homestayDetails.getName());
                    homestay.setAddress(homestayDetails.getAddress());
                    homestay.setVerificationStatus(homestayDetails.getVerificationStatus());
                    homestay.setStatus(homestayDetails.getStatus());
                    return ResponseEntity.ok(homestayRepository.save(homestay));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/homestays/{id}")
    public ResponseEntity<?> deleteHomestay(@PathVariable Long id) {
        return homestayRepository.findById(id)
                .map(homestay -> {
                    homestayRepository.delete(homestay);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // ========== BOOKINGS ==========
    @GetMapping("/bookings")
    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    @DeleteMapping("/bookings/{id}")
    public ResponseEntity<?> deleteBooking(@PathVariable Long id) {
        return bookingRepository.findById(id)
                .map(booking -> {
                    bookingRepository.delete(booking);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // ========== USERS ==========
    @GetMapping("/users")
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @PostMapping("/users")
    public User createUser(@Valid @RequestBody User user) {
        return userRepository.save(user);
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<User> updateUser(@PathVariable Long id, @Valid @RequestBody User userDetails) {
        return userRepository.findById(id)
                .map(user -> {
                    user.setUsername(userDetails.getUsername());
                    user.setEmail(userDetails.getEmail());
                    user.setFullName(userDetails.getFullName());
                    user.setRole(userDetails.getRole());
                    user.setActive(userDetails.getActive());
                    return ResponseEntity.ok(userRepository.save(user));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(user -> {
                    userRepository.delete(user);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // ========== AMENITIES ==========
    @GetMapping("/amenities")
    public List<Amenity> getAllAmenities() {
        return amenityRepository.findAll();
    }

    @PostMapping("/amenities")
    public Amenity createAmenity(@Valid @RequestBody Amenity amenity) {
        return amenityRepository.save(amenity);
    }

    @DeleteMapping("/amenities/{id}")
    public ResponseEntity<?> deleteAmenity(@PathVariable Long id) {
        return amenityRepository.findById(id)
                .map(amenity -> {
                    amenityRepository.delete(amenity);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
