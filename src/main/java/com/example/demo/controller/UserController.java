package com.example.demo.controller;

import com.example.demo.model.Booking;
import com.example.demo.model.Customer;
import com.example.demo.model.Payment;
import com.example.demo.model.User;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/user")
public class UserController {
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(UserController.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private com.example.demo.repository.ReviewRepository reviewRepository;

    @Autowired
    private com.example.demo.service.FileUploadService fileUploadService;

    @Autowired
    private com.example.demo.repository.RoomRepository roomRepository;

    @GetMapping("/profile")
    public String viewProfile(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));
        model.addAttribute("user", user);
        return "user/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam(required = false) String fullName,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) String dateOfBirth,
            @RequestParam(required = false) org.springframework.web.multipart.MultipartFile avatarFile,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(auth.getName()).orElseThrow();

        if (fullName != null && !fullName.isEmpty())
            user.setFullName(fullName);
        if (phone != null && !phone.isEmpty())
            user.setPhone(phone);
        if (address != null && !address.isEmpty())
            user.setAddress(address);
        if (dateOfBirth != null && !dateOfBirth.isEmpty()) {
            user.setDateOfBirth(java.time.LocalDate.parse(dateOfBirth));
        }

        try {
            if (avatarFile != null && !avatarFile.isEmpty()) {
                String avatarUrl = fileUploadService.saveFile(avatarFile);
                user.setAvatar(avatarUrl);
            }
        } catch (java.io.IOException e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi tải ảnh lên: " + e.getMessage());
        }

        userRepository.save(user);
        redirectAttributes.addFlashAttribute("message", "Cập nhật hồ sơ thành công!");
        return "redirect:/user/profile";
    }

    @PostMapping("/upgrade/request")
    public String requestUpgrade(
            @RequestParam("upgradeProof") org.springframework.web.multipart.MultipartFile upgradeProofFile,
            @RequestParam(required = false) String upgradeReason,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(auth.getName()).orElseThrow();

        if (user.getRole() == User.Role.USER) {
            try {
                if (upgradeProofFile != null && !upgradeProofFile.isEmpty()) {
                    String proofUrl = fileUploadService.saveFile(upgradeProofFile);
                    user.setUpgradeStatus(User.UpgradeStatus.PENDING);
                    user.setUpgradeProof(proofUrl);
                    userRepository.save(user);
                    redirectAttributes.addFlashAttribute("message",
                            "Yêu cầu nâng cấp của bạn đã được gửi và chờ admin phê duyệt.");
                } else {
                    redirectAttributes.addFlashAttribute("error", "Vui lòng đính kèm bằng chứng hình ảnh.");
                }
            } catch (java.io.IOException e) {
                redirectAttributes.addFlashAttribute("error", "Lỗi khi lưu bằng chứng: " + e.getMessage());
            }
        } else {
            redirectAttributes.addFlashAttribute("error", "Tài khoản của bạn đã là chủ homestay!");
        }
        return "redirect:/user/profile";
    }

    @GetMapping("/bookings")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public String listUserBookings(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(auth.getName()).orElseThrow();
        logger.info("[BOOKINGS] Fetching history for user: {}", user.getEmail());

        List<Booking> bookings = new java.util.ArrayList<>();
        java.util.Map<Long, Boolean> reviewedMap = new java.util.HashMap<>();
        java.util.Map<Long, Boolean> canReviewMap = new java.util.HashMap<>();
        java.util.Map<Long, com.example.demo.model.Review> reviewMap = new java.util.HashMap<>();

        try {
            List<Customer> customers = customerRepository.findByEmail(user.getEmail());
            if (!customers.isEmpty()) {
                bookings = bookingRepository.findByCustomer(customers.get(0));
                logger.info("[BOOKINGS] Found {} bookings for customer", bookings.size());
                java.time.LocalDate today = java.time.LocalDate.now();

                for (Booking b : bookings) {
                    try {
                        com.example.demo.model.Review review = reviewRepository.findByBookingId(b.getId()).orElse(null);
                        reviewedMap.put(b.getId(), review != null);
                        reviewMap.put(b.getId(), review);

                        boolean canReview = b.getCheckOutDate() != null
                                && (today.isAfter(b.getCheckOutDate()) || today.isEqual(b.getCheckOutDate()))
                                && b.getStatus() != Booking.BookingStatus.CANCELLED;
                        canReviewMap.put(b.getId(), canReview);

                        // Safely initialize lazy fields
                        if (b.getHomestay() != null) {
                            String name = b.getHomestay().getName();
                            logger.debug("[BOOKINGS] Initialized homestay: {} for booking {}", name, b.getId());
                        }
                        if (b.getCustomer() != null) {
                            String cName = b.getCustomer().getFullName();
                            logger.debug("[BOOKINGS] Initialized customer: {} for booking {}", cName, b.getId());
                        }
                    } catch (Exception e) {
                        logger.error("[BOOKINGS] Error processing individual booking ID " + b.getId(), e);
                    }
                }
            } else {
                logger.warn("[BOOKINGS] No customer found for email: {}", user.getEmail());
            }

            java.util.Map<Long, Boolean> paidMap = new java.util.HashMap<>();
            for (Booking b : bookings) {
                try {
                    paidMap.put(b.getId(), b.isPaid());
                } catch (Exception e) {
                    logger.error("[BOOKINGS] Error calculating paid status for booking " + b.getId(), e);
                    paidMap.put(b.getId(), false);
                }
            }

            model.addAttribute("bookings", bookings);
            model.addAttribute("reviewedMap", reviewedMap);
            model.addAttribute("canReviewMap", canReviewMap);
            model.addAttribute("reviewMap", reviewMap);
            model.addAttribute("paidMap", paidMap);

            logger.info("[BOOKINGS] Model preparation complete, returning view");
            return "user/bookings";
        } catch (Exception e) {
            logger.error("[BOOKINGS] Critical error in listUserBookings", e);
            throw e;
        }
    }

    @Autowired
    private com.example.demo.service.EmailService emailService;

    @SuppressWarnings("null")
    @PostMapping("/bookings/cancel/{id}")
    public String cancelBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(auth.getName()).orElseThrow();

        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng"));

        // Verification: Ensure the booking belongs to the user
        if (!booking.getCustomer().getEmail().equals(user.getEmail())) {
            redirectAttributes.addFlashAttribute("error", "Bạn không có quyền hủy đơn đặt phòng này!");
            return "redirect:/user/bookings";
        }

        if (booking.getStatus() == Booking.BookingStatus.CANCELLED) {
            redirectAttributes.addFlashAttribute("error", "Đơn đặt phòng này đã được hủy trước đó!");
            return "redirect:/user/bookings";
        }

        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate checkInDate = booking.getCheckInDate();

        // Rule: At least 1 day before check-in
        if (today.isAfter(checkInDate.minusDays(1))) {
            redirectAttributes.addFlashAttribute("error",
                    "Chỉ có thể hủy và hoàn tiền trước ngày check-in ít nhất 1 ngày!");
            return "redirect:/user/bookings";
        }

        boolean wasPaid = booking.isPaid();
        if (wasPaid) {
            if (booking.getPayments() != null) {
                for (Payment p : booking.getPayments()) {
                    if (p.getStatus() == Payment.PaymentStatus.COMPLETED) {
                        p.setStatus(Payment.PaymentStatus.REFUNDED);
                        p.setNotes((p.getNotes() != null ? p.getNotes() + " | " : "") + "Tự động hoàn tiền do hủy đơn");
                    }
                }
            }
            booking.setCancellationReason("Hủy bởi khách hàng (Đã tự động hoàn tiền)");
        } else {
            booking.setCancellationReason("Hủy bởi khách hàng (Đơn chưa thanh toán)");
        }

        // Release the room if applicable
        if (booking.getRoom() != null) {
            com.example.demo.model.Room room = booking.getRoom();
            room.setStatus(com.example.demo.model.Room.RoomStatus.AVAILABLE);
            roomRepository.save(room);
        }

        booking.setStatus(Booking.BookingStatus.CANCELLED);
        booking.setCancelledAt(java.time.LocalDateTime.now());
        booking.setCancelledBy(user.getId());

        bookingRepository.save(booking);

        // Send cancellation email
        try {
            String to = booking.getCustomer().getEmail();
            String totalFormatted = String.format("%,.0f", booking.getTotalAmount());
            String homestayName = booking.getHomestay().getName();

            if (wasPaid) {
                // Email for PAID booking - with refund notice
                String subject = "🔄 Đã hủy và hoàn tiền - " + booking.getBookingCode() + " | TripAI";

                String htmlContent = "<!DOCTYPE html><html><head><meta charset='UTF-8'></head>"
                        + "<body style='margin: 0; padding: 0; background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%); font-family: \"Segoe UI\", Roboto, Arial, sans-serif;'>"
                        + "<div style='padding: 40px 20px;'>"
                        + "<div style='max-width: 650px; margin: 0 auto; background: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 20px 60px rgba(0,0,0,0.3);'>"

                        // Header
                        + "<div style='background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%); padding: 50px 30px; text-align: center;'>"
                        + "<div style='background: rgba(255,255,255,0.2); width: 80px; height: 80px; border-radius: 50%; margin: 0 auto 20px; display: flex; align-items: center; justify-content: center; border: 3px solid rgba(255,255,255,0.4);'>"
                        + "<span style='font-size: 40px;'>🔄</span>"
                        + "</div>"
                        + "<h1 style='margin: 0; color: #ffffff; font-size: 32px; font-weight: 800;'>TripAI</h1>"
                        + "<p style='margin: 10px 0 0; color: rgba(255,255,255,0.9); font-size: 16px;'>Homestay Booking System</p>"
                        + "</div>"

                        // Message
                        + "<div style='padding: 40px 30px; text-align: center;'>"
                        + "<div style='display: inline-block; background: #ef4444; color: white; padding: 12px 30px; border-radius: 50px; font-size: 16px; font-weight: 700; margin-bottom: 20px;'>"
                        + "ĐÃ HỦY ĐẶT PHÒNG"
                        + "</div>"
                        + "<h2 style='color: #1a202c; margin: 20px 0 10px; font-size: 24px; font-weight: 700;'>Xin chào, "
                        + booking.getCustomer().getFullName() + "!</h2>"
                        + "<p style='color: #64748b; font-size: 15px; line-height: 1.6;'>Đơn đặt phòng của bạn đã được hủy thành công. Chúng tôi đã tiến hành hoàn tiền tự động cho bạn.</p>"
                        + "</div>"

                        // Booking info
                        + "<div style='padding: 0 30px 30px;'>"
                        + "<div style='background: #f8fafc; border-radius: 12px; padding: 25px; margin-bottom: 25px; border: 2px solid #e2e8f0;'>"
                        + "<table style='width: 100%; border-collapse: collapse;'>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px;'>Mã đặt phòng</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #1e293b;'>"
                        + booking.getBookingCode() + "</td></tr>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px; border-top: 1px solid #e2e8f0;'>Homestay</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #1e293b; border-top: 1px solid #e2e8f0;'>"
                        + homestayName + "</td></tr>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px; border-top: 1px solid #e2e8f0;'>Ngày nhận phòng</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #1e293b; border-top: 1px solid #e2e8f0;'>"
                        + booking.getCheckInDate() + "</td></tr>"
                        + "</table>"
                        + "</div>"

                        // Refund notice
                        + "<div style='background: linear-gradient(to right, #dcfce7, #bbf7d0); border-radius: 12px; padding: 25px; margin-bottom: 25px; border-left: 4px solid #10b981;'>"
                        + "<div style='color: #065f46; font-size: 16px; font-weight: 700; margin-bottom: 10px;'>💰 Thông tin hoàn tiền</div>"
                        + "<div style='color: #047857; font-size: 14px; line-height: 1.6;'>"
                        + "Số tiền <strong>" + totalFormatted
                        + " VND</strong> sẽ được hoàn lại vào tài khoản MoMo của bạn trong vòng 3-5 ngày làm việc."
                        + "</div>"
                        + "</div>"

                        // Note
                        + "<div style='background: #fef3c7; border-radius: 12px; padding: 20px; border-left: 4px solid #f59e0b;'>"
                        + "<div style='color: #92400e; font-size: 13px; line-height: 1.6;'>"
                        + "Nếu bạn có bất kỳ thắc mắc nào về việc hoàn tiền, vui lòng liên hệ với chúng tôi qua email hoặc hotline hỗ trợ."
                        + "</div>"
                        + "</div>"
                        + "</div>"

                        // Footer
                        + "<div style='background: #1e293b; padding: 30px; text-align: center; color: #94a3b8;'>"
                        + "<p style='margin: 0 0 10px; font-size: 14px; font-weight: 600; color: #cbd5e1;'>TripAI - Nền tảng đặt phòng Homestay hàng đầu Việt Nam</p>"
                        + "<p style='margin: 0; font-size: 13px;'>Rất tiếc khi không thể phục vụ bạn lần này. Hẹn gặp lại! 🙏</p>"
                        + "</div>"

                        + "</div></div></body></html>";

                emailService.sendHtmlMail(to, subject, htmlContent);

            } else {
                // Email for UNPAID booking - simple cancellation notice
                String subject = "❌ Đã hủy đặt phòng - " + booking.getBookingCode() + " | TripAI";

                String htmlContent = "<!DOCTYPE html><html><head><meta charset='UTF-8'></head>"
                        + "<body style='margin: 0; padding: 0; background: linear-gradient(135deg, #a8edea 0%, #fed6e3 100%); font-family: \"Segoe UI\", Roboto, Arial, sans-serif;'>"
                        + "<div style='padding: 40px 20px;'>"
                        + "<div style='max-width: 650px; margin: 0 auto; background: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 20px 60px rgba(0,0,0,0.3);'>"

                        // Header
                        + "<div style='background: linear-gradient(135deg, #64748b 0%, #475569 100%); padding: 50px 30px; text-align: center;'>"
                        + "<div style='background: rgba(255,255,255,0.2); width: 80px; height: 80px; border-radius: 50%; margin: 0 auto 20px; display: flex; align-items: center; justify-content: center; border: 3px solid rgba(255,255,255,0.4);'>"
                        + "<span style='font-size: 40px;'>❌</span>"
                        + "</div>"
                        + "<h1 style='margin: 0; color: #ffffff; font-size: 32px; font-weight: 800;'>TripAI</h1>"
                        + "<p style='margin: 10px 0 0; color: rgba(255,255,255,0.9); font-size: 16px;'>Homestay Booking System</p>"
                        + "</div>"

                        // Message
                        + "<div style='padding: 40px 30px; text-align: center;'>"
                        + "<div style='display: inline-block; background: #64748b; color: white; padding: 12px 30px; border-radius: 50px; font-size: 16px; font-weight: 700; margin-bottom: 20px;'>"
                        + "ĐÃ HỦY ĐẶT PHÒNG"
                        + "</div>"
                        + "<h2 style='color: #1a202c; margin: 20px 0 10px; font-size: 24px; font-weight: 700;'>Xin chào, "
                        + booking.getCustomer().getFullName() + "!</h2>"
                        + "<p style='color: #64748b; font-size: 15px; line-height: 1.6;'>Đơn đặt phòng của bạn đã được hủy thành công.</p>"
                        + "</div>"

                        // Booking info
                        + "<div style='padding: 0 30px 30px;'>"
                        + "<div style='background: #f8fafc; border-radius: 12px; padding: 25px; margin-bottom: 25px; border: 2px solid #e2e8f0;'>"
                        + "<table style='width: 100%; border-collapse: collapse;'>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px;'>Mã đặt phòng</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #1e293b;'>"
                        + booking.getBookingCode() + "</td></tr>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px; border-top: 1px solid #e2e8f0;'>Homestay</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #1e293b; border-top: 1px solid #e2e8f0;'>"
                        + homestayName + "</td></tr>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px; border-top: 1px solid #e2e8f0;'>Ngày nhận phòng</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #1e293b; border-top: 1px solid #e2e8f0;'>"
                        + booking.getCheckInDate() + "</td></tr>"
                        + "<tr><td style='padding: 10px 0; color: #64748b; font-size: 14px; border-top: 1px solid #e2e8f0;'>Trạng thái thanh toán</td><td style='padding: 10px 0; text-align: right; font-weight: 700; color: #ef4444; border-top: 1px solid #e2e8f0;'>Chưa thanh toán</td></tr>"
                        + "</table>"
                        + "</div>"

                        // Note
                        + "<div style='background: #dbeafe; border-radius: 12px; padding: 20px; border-left: 4px solid #3b82f6;'>"
                        + "<div style='color: #1e40af; font-size: 13px; line-height: 1.6;'>"
                        + "Bạn có thể đặt phòng mới bất kỳ lúc nào. Chúng tôi luôn sẵn sàng phục vụ bạn!"
                        + "</div>"
                        + "</div>"
                        + "</div>"

                        // Footer
                        + "<div style='background: #1e293b; padding: 30px; text-align: center; color: #94a3b8;'>"
                        + "<p style='margin: 0 0 10px; font-size: 14px; font-weight: 600; color: #cbd5e1;'>TripAI - Nền tảng đặt phòng Homestay hàng đầu Việt Nam</p>"
                        + "<p style='margin: 0; font-size: 13px;'>Hẹn gặp lại bạn trong những chuyến đi tiếp theo! 🌟</p>"
                        + "</div>"

                        + "</div></div></body></html>";

                emailService.sendHtmlMail(to, subject, htmlContent);
            }
        } catch (Exception e) {
            System.err.println("Failed to send cancellation email: " + e.getMessage());
        }

        if (wasPaid) {
            redirectAttributes.addFlashAttribute("message",
                    "Đã hủy đơn đặt phòng và hệ thống đã hoàn tiền tự động cho bạn!");
        } else {
            redirectAttributes.addFlashAttribute("message", "Đã hủy đơn đặt phòng thành công!");
        }
        return "redirect:/user/bookings";
    }
}
