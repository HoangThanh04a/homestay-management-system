package com.example.demo.controller.api;

import com.example.demo.model.Booking;
import com.example.demo.model.Room;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.RoomRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class BookingRestController {

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @GetMapping("/homestays/{id}/rooms/availability")
    public List<Map<String, Object>> getRoomAvailability(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {

        List<Room> rooms = roomRepository.findByHomestayId(id);
        List<Map<String, Object>> result = new ArrayList<>();

        for (Room room : rooms) {
            Map<String, Object> roomData = new HashMap<>();
            roomData.put("id", room.getId());
            roomData.put("name", room.getRoomNumber());
            roomData.put("roomType", room.getRoomType() != null ? room.getRoomType().getName() : "N/A");
            roomData.put("price", room.getPrice());

            // Check for maintenance first
            if (room.getStatus() == Room.RoomStatus.MAINTENANCE) {
                roomData.put("status", "MAINTENANCE");
            } else {
                // Check if there are any conflicting bookings
                List<Booking> conflicts = bookingRepository.findConflictingBookingsByRoom(
                        room.getId(), checkIn, checkOut,
                        List.of(Booking.BookingStatus.CANCELLED));

                if (!conflicts.isEmpty()) {
                    roomData.put("status", "BOOKED");
                } else {
                    roomData.put("status", "AVAILABLE");
                }
            }
            result.add(roomData);
        }

        return result;
    }
}
