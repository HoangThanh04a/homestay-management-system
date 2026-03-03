package com.example.demo.controller;

import com.example.demo.model.Booking;
import com.example.demo.model.Customer;
import com.example.demo.model.Payment;
import com.example.demo.model.User;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/payments")
public class PaymentController {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @GetMapping
    public String listPayments(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User currentUser = userRepository.findByUsername(username).orElse(null);
        
        List<Payment> payments;
        
        // Nếu là USER, chỉ hiển thị thanh toán của họ
        if (currentUser != null && currentUser.getRole() == User.Role.USER) {
            Customer customer = customerRepository.findByEmail(currentUser.getEmail()).stream()
                    .findFirst()
                    .orElse(null);
            
            if (customer != null) {
                // Lấy tất cả booking của customer
                List<Booking> customerBookings = bookingRepository.findByCustomerId(customer.getId());
                // Lấy tất cả payment của các booking đó
                payments = customerBookings.stream()
                        .flatMap(booking -> paymentRepository.findByBookingId(booking.getId()).stream())
                        .collect(Collectors.toList());
            } else {
                payments = List.of();
            }
            model.addAttribute("isUserView", true);
        } else {
            // ADMIN xem tất cả
            payments = paymentRepository.findAll();
            model.addAttribute("isUserView", false);
        }
        
        model.addAttribute("payments", payments);
        return "payment/list-payment";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        // Chỉ ADMIN mới có quyền tạo payment
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User currentUser = userRepository.findByUsername(username).orElse(null);
        
        if (currentUser == null || currentUser.getRole() != User.Role.ADMIN) {
            return "redirect:/payments";
        }
        
        model.addAttribute("payment", new Payment());
        model.addAttribute("bookings", bookingRepository.findAll());
        model.addAttribute("methods", Payment.PaymentMethod.values());
        model.addAttribute("statuses", Payment.PaymentStatus.values());
        return "payment/create-payment";
    }

    @PostMapping("/create")
    public String createPayment(@ModelAttribute Payment payment,
                                @RequestParam("booking.id") Long bookingId,
                                RedirectAttributes redirectAttributes) {
        // Chỉ ADMIN mới có quyền tạo payment
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User currentUser = userRepository.findByUsername(username).orElse(null);
        
        if (currentUser == null || currentUser.getRole() != User.Role.ADMIN) {
            return "redirect:/payments";
        }
        
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        payment.setBooking(booking);
        paymentRepository.save(payment);
        redirectAttributes.addFlashAttribute("message", "Thanh toán đã được ghi nhận thành công!");
        return "redirect:/payments";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        // Chỉ ADMIN mới có quyền sửa payment
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User currentUser = userRepository.findByUsername(username).orElse(null);
        
        if (currentUser == null || currentUser.getRole() != User.Role.ADMIN) {
            return "redirect:/payments";
        }
        
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy thanh toán"));
        model.addAttribute("payment", payment);
        model.addAttribute("bookings", bookingRepository.findAll());
        model.addAttribute("methods", Payment.PaymentMethod.values());
        model.addAttribute("statuses", Payment.PaymentStatus.values());
        return "payment/update-payment";
    }

    @PostMapping("/update/{id}")
    public String updatePayment(@PathVariable Long id,
                               @ModelAttribute Payment payment,
                               @RequestParam("booking.id") Long bookingId,
                               RedirectAttributes redirectAttributes) {
        // Chỉ ADMIN mới có quyền sửa payment
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User currentUser = userRepository.findByUsername(username).orElse(null);
        
        if (currentUser == null || currentUser.getRole() != User.Role.ADMIN) {
            return "redirect:/payments";
        }
        
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        payment.setId(id);
        payment.setBooking(booking);
        paymentRepository.save(payment);
        redirectAttributes.addFlashAttribute("message", "Thanh toán đã được cập nhật thành công!");
        return "redirect:/payments";
    }

    @GetMapping("/delete/{id}")
    public String deletePayment(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        // Chỉ ADMIN mới có quyền xóa payment
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User currentUser = userRepository.findByUsername(username).orElse(null);
        
        if (currentUser == null || currentUser.getRole() != User.Role.ADMIN) {
            return "redirect:/payments";
        }
        
        paymentRepository.deleteById(id);
        redirectAttributes.addFlashAttribute("message", "Thanh toán đã được xóa thành công!");
        return "redirect:/payments";
    }
}

