package com.example.demo.controller.api;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/homestay") // Mapping matches SecurityConfig hasRole('HOMESTAY')
public class HostRestController {

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    private User getCurrentHost() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Host not found"));
    }

    // ========== HOMESTAYS ==========
    @GetMapping("/homestays")
    public List<Homestay> getMyHomestays() {
        return homestayRepository.findByHost(getCurrentHost());
    }

    @PostMapping("/homestays")
    public Homestay createHomestay(@Valid @RequestBody Homestay homestay) {
        homestay.setHost(getCurrentHost());
        homestay.setVerificationStatus(Homestay.VerificationStatus.PENDING);
        return homestayRepository.save(homestay);
    }

    @PutMapping("/homestays/{id}")
    public ResponseEntity<Homestay> updateMyHomestay(@PathVariable Long id, @Valid @RequestBody Homestay homestayDetails) {
        User currentHost = getCurrentHost();
        return homestayRepository.findById(id)
                .map(homestay -> {
                    if (!homestay.getHost().getId().equals(currentHost.getId())) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<Homestay>build();
                    }
                    homestay.setName(homestayDetails.getName());
                    homestay.setAddress(homestayDetails.getAddress());
                    homestay.setDescription(homestayDetails.getDescription());
                    // Host cannot change verification status
                    return ResponseEntity.ok(homestayRepository.save(homestay));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // ========== BOOKINGS ==========
    @GetMapping("/bookings")
    public List<Booking> getMyBookings() {
        User currentHost = getCurrentHost();
        List<Homestay> myHomestays = homestayRepository.findByHost(currentHost);
        return myHomestays.stream()
                .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                .collect(Collectors.toList());
    }

    @PostMapping("/bookings/{id}/confirm")
    public ResponseEntity<Booking> confirmBooking(@PathVariable Long id) {
        User currentHost = getCurrentHost();
        return bookingRepository.findById(id)
                .map(booking -> {
                    if (!booking.getHomestay().getHost().getId().equals(currentHost.getId())) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<Booking>build();
                    }
                    booking.setStatus(Booking.BookingStatus.CONFIRMED);
                    return ResponseEntity.ok(bookingRepository.save(booking));
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
