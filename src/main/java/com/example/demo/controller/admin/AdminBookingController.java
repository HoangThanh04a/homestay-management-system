package com.example.demo.controller.admin;

import com.example.demo.model.Booking;
import com.example.demo.model.User;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/admin/bookings")
public class AdminBookingController {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    // List all bookings with filters
    @GetMapping
    public String listBookings(
            @RequestParam(required = false) Booking.BookingStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Model model) {
        
        List<Booking> bookings = bookingRepository.findAll();
        
        // Apply filters
        if (status != null) {
            bookings = bookings.stream()
                .filter(b -> b.getStatus() == status)
                .toList();
        }
        
        if (search != null && !search.isEmpty()) {
            bookings = bookings.stream()
                .filter(b -> (b.getCustomer() != null && 
                            b.getCustomer().getFullName().toLowerCase().contains(search.toLowerCase())) ||
                           (b.getHomestay() != null &&
                            b.getHomestay().getName().toLowerCase().contains(search.toLowerCase())))
                .toList();
        }
        
        model.addAttribute("bookings", bookings);
        model.addAttribute("statuses", Booking.BookingStatus.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("search", search);
        
        return "admin/bookings/list";
    }

    // View booking details
    @GetMapping("/view/{id}")
    public String viewBooking(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        model.addAttribute("booking", booking);
        model.addAttribute("statuses", Booking.BookingStatus.values());
        return "admin/bookings/view";
    }

    // Update booking status
    @PostMapping("/update-status/{id}")
    public String updateBookingStatus(
            @PathVariable Long id,
            @RequestParam Booking.BookingStatus status,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {
        
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        booking.setStatus(status);
        if (notes != null && !notes.isEmpty()) {
            booking.setNotes(notes);
        }
        
        bookingRepository.save(booking);
        redirectAttributes.addFlashAttribute("success", "Cập nhật trạng thái đặt phòng thành công!");
        return "redirect:/admin/bookings/view/" + id;
    }

    // Cancel booking
    @PostMapping("/cancel/{id}")
    public String cancelBooking(
            @PathVariable Long id,
            @RequestParam(required = false) String cancelReason,
            RedirectAttributes redirectAttributes) {
        
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        booking.setStatus(Booking.BookingStatus.CANCELLED);
        booking.setCancelledAt(LocalDateTime.now());
        
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User admin = userRepository.findByUsername(auth.getName()).orElse(null);
        if (admin != null) {
            booking.setCancelledBy(admin.getId());
        }
        
        if (cancelReason != null && !cancelReason.isEmpty()) {
            booking.setCancellationReason(cancelReason);
        }
        
        bookingRepository.save(booking);
        redirectAttributes.addFlashAttribute("success", "Đã hủy đặt phòng thành công!");
        return "redirect:/admin/bookings/view/" + id;
    }

    // Confirm booking
    @PostMapping("/confirm/{id}")
    public String confirmBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        booking.setStatus(Booking.BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
        
        redirectAttributes.addFlashAttribute("success", "Đã xác nhận đặt phòng thành công!");
        return "redirect:/admin/bookings/view/" + id;
    }

    // Check-in
    @PostMapping("/check-in/{id}")
    public String checkIn(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        booking.setStatus(Booking.BookingStatus.CHECKED_IN);
        booking.setCheckInTime(LocalDateTime.now());
        bookingRepository.save(booking);
        
        redirectAttributes.addFlashAttribute("success", "Check-in thành công!");
        return "redirect:/admin/bookings/view/" + id;
    }

    // Check-out
    @PostMapping("/check-out/{id}")
    public String checkOut(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        booking.setStatus(Booking.BookingStatus.COMPLETED);
        booking.setCheckOutTime(LocalDateTime.now());
        bookingRepository.save(booking);
        
        redirectAttributes.addFlashAttribute("success", "Check-out thành công!");
        return "redirect:/admin/bookings/view/" + id;
    }

    // Delete booking (soft delete recommended)
    @PostMapping("/delete/{id}")
    public String deleteBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy đặt phòng!");
            return "redirect:/admin/bookings";
        }
        
        try {
            bookingRepository.hardDeleteById(id);
            redirectAttributes.addFlashAttribute("success", "Xóa đặt phòng vĩnh viễn thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa đặt phòng! Có thể do ràng buộc dữ liệu thanh toán hoặc dịch vụ liên quan.");
        }
        
        return "redirect:/admin/bookings";
    }
}
