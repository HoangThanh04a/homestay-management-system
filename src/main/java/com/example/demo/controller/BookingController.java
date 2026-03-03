package com.example.demo.controller;

import com.example.demo.model.Booking;
import com.example.demo.model.Customer;
import com.example.demo.model.Homestay;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.HomestayRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Controller
@RequestMapping("/bookings")
public class BookingController {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private com.example.demo.service.EmailService emailService;

    @GetMapping
    public String listBookings(Model model) {
        List<Booking> bookings = bookingRepository.findAll();
        model.addAttribute("bookings", bookings);
        return "booking/list-booking";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("booking", new Booking());
        model.addAttribute("homestays", homestayRepository.findAll());
        model.addAttribute("customers", customerRepository.findAll());
        model.addAttribute("statuses", Booking.BookingStatus.values());
        return "booking/create-booking";
    }

    @PostMapping("/create")
    public String createBooking(@ModelAttribute Booking booking,
            @RequestParam("homestay.id") Long homestayId,
            @RequestParam("customer.id") Long customerId,
            RedirectAttributes redirectAttributes) {
        Homestay homestay = homestayRepository.findById(homestayId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khách hàng"));

        booking.setHomestay(homestay);
        booking.setCustomer(customer);

        // Generate auto-incrementing booking code
        if (booking.getBookingCode() == null || booking.getBookingCode().isEmpty()) {
            booking.setBookingCode(generateBookingCode());
        }

        // Calculate number of nights
        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setNumberOfNights((int) java.time.temporal.ChronoUnit.DAYS.between(
                    booking.getCheckInDate(), booking.getCheckOutDate()));
        }

        bookingRepository.save(booking);

        // Gửi email xác nhận (Nếu có email khách hàng)
        if (customer.getEmail() != null && !customer.getEmail().isEmpty()) {
            try {
                String subject = "Thông báo đặt phòng mới - Mã đơn: " + booking.getBookingCode();
                String content = String.format(
                        "Chào %s,\n\n" +
                                "Chúng tôi xin thông báo đơn đặt phòng của bạn đã được tạo thành công trên hệ thống.\n\n"
                                +
                                "Chi tiết đơn hàng:\n" +
                                "- Mã đặt phòng: %s\n" +
                                "- Homestay: %s\n" +
                                "- Ngày nhận phòng: %s\n" +
                                "- Ngày trả phòng: %s\n" +
                                "- Trạng thái: %s\n\n" +
                                "Trân trọng,\n" +
                                "Đội ngũ quản trị TripAI",
                        customer.getFullName(),
                        booking.getBookingCode(),
                        homestay.getName(),
                        booking.getCheckInDate(),
                        booking.getCheckOutDate(),
                        booking.getStatus());
                emailService.sendMail(customer.getEmail(), subject, content);
            } catch (Exception e) {
                System.err.println("Admin create booking: Failed to send email: " + e.getMessage());
            }
        }

        redirectAttributes.addFlashAttribute("message", "Đặt phòng đã được tạo thành công!");
        return "redirect:/bookings";
    }

    // Phương thức tạo mã booking tự động tăng
    private String generateBookingCode() {
        java.util.Optional<Booking> latestBooking = bookingRepository.findTopByOrderByIdDesc();
        int nextNumber = 1;

        if (latestBooking.isPresent()) {
            String lastCode = latestBooking.get().getBookingCode();
            // Lấy phần số từ mã booking (ví dụ: BK0001 -> 0001)
            try {
                String numberPart = lastCode.replaceAll("[^0-9]", "");
                if (!numberPart.isEmpty()) {
                    nextNumber = Integer.parseInt(numberPart) + 1;
                }
            } catch (Exception e) {
                // Nếu có lỗi, sử dụng ID + 1
                nextNumber = latestBooking.get().getId().intValue() + 1;
            }
        }

        // Format: BK0001, BK0002, ..., BK9999
        return String.format("BK%04d", nextNumber);
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        model.addAttribute("booking", booking);
        model.addAttribute("homestays", homestayRepository.findAll());
        model.addAttribute("customers", customerRepository.findAll());
        model.addAttribute("statuses", Booking.BookingStatus.values());
        return "booking/update-booking";
    }

    @PostMapping("/update/{id}")
    public String updateBooking(@PathVariable Long id,
            @ModelAttribute Booking booking,
            @RequestParam("homestay.id") Long homestayId,
            @RequestParam("customer.id") Long customerId,
            RedirectAttributes redirectAttributes) {
        Homestay homestay = homestayRepository.findById(homestayId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khách hàng"));

        booking.setId(id);
        booking.setHomestay(homestay);
        booking.setCustomer(customer);

        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setNumberOfNights((int) java.time.temporal.ChronoUnit.DAYS.between(
                    booking.getCheckInDate(), booking.getCheckOutDate()));
        }
        bookingRepository.save(booking);
        redirectAttributes.addFlashAttribute("message", "Đặt phòng đã được cập nhật thành công!");
        return "redirect:/bookings";
    }

    @GetMapping("/delete/{id}")
    public String deleteBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        bookingRepository.deleteById(id);
        redirectAttributes.addFlashAttribute("message", "Đặt phòng đã được xóa thành công!");
        return "redirect:/bookings";
    }

    @GetMapping("/checkin/{id}")
    public String checkIn(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        booking.setStatus(Booking.BookingStatus.CHECKED_IN);
        booking.setCheckInTime(java.time.LocalDateTime.now());
        bookingRepository.save(booking);
        redirectAttributes.addFlashAttribute("message", "Check-in thành công!");
        return "redirect:/bookings";
    }

    @GetMapping("/checkout/{id}")
    public String checkOut(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        booking.setStatus(Booking.BookingStatus.COMPLETED);
        booking.setCheckOutTime(java.time.LocalDateTime.now());
        bookingRepository.save(booking);
        redirectAttributes.addFlashAttribute("message", "Check-out thành công!");
        return "redirect:/bookings";
    }
}
