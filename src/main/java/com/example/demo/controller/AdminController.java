package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.HomestayRepository;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.ReviewRepository;
import com.example.demo.repository.CustomerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminController {

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private HomestayRepository homestayRepository;

        @Autowired
        private BookingRepository bookingRepository;

        @Autowired
        private PaymentRepository paymentRepository;

        @Autowired
        private ReviewRepository reviewRepository;

        @Autowired
        private CustomerRepository customerRepository;

        @Autowired
        private PasswordEncoder passwordEncoder;

        // ========== DASHBOARD & STATISTICS ==========
        @GetMapping("/dashboard")
        public String dashboard(Model model) {
                try {
                        List<User> allUsers = userRepository.findAll();
                        long totalUsers = allUsers != null ? allUsers.size() : 0;
                        long adminUsers = allUsers != null
                                        ? allUsers.stream().filter(u -> u.getRole() == User.Role.ADMIN).count()
                                        : 0;
                        long homestayUsers = allUsers != null
                                        ? allUsers.stream().filter(u -> u.getRole() == User.Role.HOMESTAY).count()
                                        : 0;
                        long lockedAccounts = allUsers != null
                                        ? allUsers.stream().filter(u -> u.getActive() != null && !u.getActive()).count()
                                        : 0;

                        LocalDateTime firstDayOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0)
                                        .withSecond(0);
                        long newUsersThisMonth = allUsers != null ? allUsers.stream()
                                        .filter(u -> u.getCreatedAt() != null
                                                        && u.getCreatedAt().isAfter(firstDayOfMonth))
                                        .count() : 0;

                        long totalHomestays = homestayRepository.count();
                        long totalBookings = bookingRepository.count();

                        List<Booking> allBookings = bookingRepository.findAll();
                        long pendingBookings = allBookings != null
                                        ? allBookings.stream()
                                                        .filter(b -> b.getStatus() == Booking.BookingStatus.PENDING)
                                                        .count()
                                        : 0;
                        long confirmedBookings = allBookings != null
                                        ? allBookings.stream()
                                                        .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED)
                                                        .count()
                                        : 0;
                        long checkedInBookings = allBookings != null
                                        ? allBookings.stream()
                                                        .filter(b -> b.getStatus() == Booking.BookingStatus.CHECKED_IN)
                                                        .count()
                                        : 0;
                        long cancelledBookings = allBookings != null
                                        ? allBookings.stream()
                                                        .filter(b -> b.getStatus() == Booking.BookingStatus.CANCELLED)
                                                        .count()
                                        : 0;

                        List<Payment> allPayments = paymentRepository.findAll();
                        Double totalRevenue = 0.0;
                        Double totalRefunds = 0.0;
                        if (allPayments != null) {
                                totalRevenue = allPayments.stream()
                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                                                .mapToDouble(p -> p.getAmount() != null ? p.getAmount().doubleValue()
                                                                : 0.0)
                                                .sum();
                                totalRefunds = allPayments.stream()
                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.REFUNDED)
                                                .mapToDouble(p -> p.getAmount() != null ? p.getAmount().doubleValue()
                                                                : 0.0)
                                                .sum();
                        }

                        Double monthlyRevenue = paymentRepository.getTotalRevenue(firstDayOfMonth, LocalDateTime.now());
                        if (monthlyRevenue == null)
                                monthlyRevenue = 0.0;

                        long totalCustomers = customerRepository.count();

                        // Đếm số yêu cầu nâng cấp đang chờ
                        long pendingUpgradeRequests = userRepository.countByUpgradeStatus(User.UpgradeStatus.PENDING);

                        model.addAttribute("totalUsers", totalUsers);
                        model.addAttribute("adminUsers", adminUsers);
                        model.addAttribute("homestayUsers", homestayUsers);
                        model.addAttribute("lockedAccounts", lockedAccounts);
                        model.addAttribute("newUsersThisMonth", newUsersThisMonth);

                        model.addAttribute("totalHomestays", totalHomestays);

                        model.addAttribute("totalBookings", totalBookings);
                        model.addAttribute("pendingBookings", pendingBookings);
                        model.addAttribute("confirmedBookings", confirmedBookings);
                        model.addAttribute("checkedInBookings", checkedInBookings);
                        model.addAttribute("cancelledBookings", cancelledBookings);

                        model.addAttribute("totalRevenue", totalRevenue);
                        model.addAttribute("totalRefunds", totalRefunds);
                        model.addAttribute("monthlyRevenue", monthlyRevenue);
                        model.addAttribute("totalCustomers", totalCustomers);
                        model.addAttribute("pendingUpgradeRequests", pendingUpgradeRequests);

                } catch (Exception e) {
                        // Log error and set default values
                        System.err.println("Error loading dashboard: " + e.getMessage());
                        e.printStackTrace();

                        // Set all to 0 to prevent template errors
                        model.addAttribute("totalUsers", 0L);
                        model.addAttribute("adminUsers", 0L);
                        model.addAttribute("homestayUsers", 0L);
                        model.addAttribute("lockedAccounts", 0L);
                        model.addAttribute("newUsersThisMonth", 0L);
                        model.addAttribute("totalHomestays", 0L);
                        model.addAttribute("totalBookings", 0L);
                        model.addAttribute("pendingBookings", 0L);
                        model.addAttribute("confirmedBookings", 0L);
                        model.addAttribute("checkedInBookings", 0L);
                        model.addAttribute("cancelledBookings", 0L);
                        model.addAttribute("totalRevenue", 0.0);
                        model.addAttribute("totalRefunds", 0.0);
                        model.addAttribute("monthlyRevenue", 0.0);
                        model.addAttribute("totalCustomers", 0L);
                        model.addAttribute("pendingUpgradeRequests", 0L);
                }

                return "admin/dashboard";
        }

        @GetMapping("/statistics")
        public String statistics(Model model) {
                return dashboard(model); // Dashboard serves as statistics page for now
        }

        // Specialized management moved to AdminUserController

        // ========== QUẢN LÝ HOMESTAY (BASIC) ==========
        // Advanced management moved to AdminHomestayController

        @GetMapping("/homestays/stats")
        public String homestayStats(Model model) {
                List<Homestay> allHomestays = homestayRepository.findAll();

                // Thống kê theo doanh thu dựa trên homestay id trong Booking
                Map<Homestay, BigDecimal> revenueByHomestay = allHomestays.stream()
                                .collect(Collectors.toMap(
                                                h -> h,
                                                h -> bookingRepository.findByHomestayId(h.getId()).stream()
                                                                .flatMap(b -> paymentRepository
                                                                                .findByBookingId(b.getId()).stream())
                                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                                                                .map(Payment::getAmount)
                                                                .reduce(BigDecimal.ZERO, BigDecimal::add)));

                // Thống kê theo đánh giá
                Map<Homestay, Double> ratingByHomestay = allHomestays.stream()
                                .collect(Collectors.toMap(
                                                h -> h,
                                                h -> h.getAverageRating() != null ? h.getAverageRating() : 0.0));

                model.addAttribute("revenueByHomestay", revenueByHomestay);
                model.addAttribute("ratingByHomestay", ratingByHomestay);
                return "admin/homestays/stats";
        }

        // Booking management moved to AdminBookingController

        // ========== QUẢN LÝ DOANH THU ==========

        @GetMapping("/revenue")
        public String revenueStats(Model model,
                        @RequestParam(required = false) Integer year,
                        @RequestParam(required = false) Integer month,
                        @RequestParam(required = false, defaultValue = "monthly") String viewType) {

                if ("all".equals(viewType)) {
                        // All-time statistics
                        java.math.BigDecimal totalRevenue = java.math.BigDecimal.ZERO; // Gross revenue
                        java.math.BigDecimal totalRefunds = java.math.BigDecimal.ZERO;
                        Map<String, java.math.BigDecimal> homestayRevenueAll = new java.util.HashMap<>();
                        Map<String, java.math.BigDecimal> monthlyTrend = new java.util.TreeMap<>(); // Key: "yyyy-MM"
                        List<Booking> allBookings = bookingRepository.findAll();
                        for (Booking b : allBookings) {
                                List<Payment> bPayments = paymentRepository.findByBookingId(b.getId());

                                java.math.BigDecimal bRev = bPayments.stream()
                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                                                .map(Payment::getAmount)
                                                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

                                java.math.BigDecimal bRefund = bPayments.stream()
                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.REFUNDED)
                                                .map(Payment::getAmount)
                                                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

                                totalRefunds = totalRefunds.add(bRefund);

                                if (bRev.compareTo(java.math.BigDecimal.ZERO) > 0) {
                                        totalRevenue = totalRevenue.add(bRev);

                                        if (b.getHomestay() != null) {
                                                String hName = b.getHomestay().getName();
                                                homestayRevenueAll.put(hName,
                                                                homestayRevenueAll.getOrDefault(hName,
                                                                                java.math.BigDecimal.ZERO).add(bRev));
                                        }

                                        // Monthly trend - admin's commission per month
                                        java.math.BigDecimal bookingCommission = bRev
                                                        .multiply(new java.math.BigDecimal("0.1"));
                                        String monthKey = b.getCheckInDate().getYear() + "-"
                                                        + String.format("%02d", b.getCheckInDate().getMonthValue());
                                        monthlyTrend.put(monthKey,
                                                        monthlyTrend.getOrDefault(monthKey, java.math.BigDecimal.ZERO)
                                                                        .add(bookingCommission));
                                }
                        }

                        // Admin gets 10% commission - this is what admin actually receives
                        java.math.BigDecimal commission = totalRevenue.multiply(new java.math.BigDecimal("0.1"));
                        java.math.BigDecimal netRevenue = commission; // Admin's net = commission (no refund deduction)

                        model.addAttribute("totalRevenue", totalRevenue);
                        model.addAttribute("totalRefunds", totalRefunds);
                        model.addAttribute("commission", commission);
                        model.addAttribute("netRevenue", netRevenue); // Admin receives this
                        model.addAttribute("homestayRevenue", homestayRevenueAll);
                        model.addAttribute("monthlyTrend", monthlyTrend);
                        model.addAttribute("viewType", "all");

                } else {
                        // Monthly statistics
                        if (year == null)
                                year = LocalDateTime.now().getYear();
                        if (month == null)
                                month = LocalDateTime.now().getMonthValue();

                        LocalDateTime startDate = LocalDateTime.of(year, month, 1, 0, 0);
                        LocalDateTime endDate = startDate.plusMonths(1).minusSeconds(1);

                        java.math.BigDecimal totalRevenue = java.math.BigDecimal.ZERO; // Gross revenue
                        java.math.BigDecimal totalRefunds = java.math.BigDecimal.ZERO;
                        Map<String, java.math.BigDecimal> homestayRevenueMonthly = new java.util.HashMap<>();
                        Map<Integer, java.math.BigDecimal> dailyRevenue = new java.util.TreeMap<>();

                        int daysInMonth = startDate.toLocalDate().lengthOfMonth();
                        for (int i = 1; i <= daysInMonth; i++) {
                                dailyRevenue.put(i, java.math.BigDecimal.ZERO);
                        }

                        List<Booking> monthlyBookings = bookingRepository.findAll().stream()
                                        .filter(b -> !b.getCheckInDate().atStartOfDay().isBefore(startDate) &&
                                                        !b.getCheckInDate().atStartOfDay().isAfter(endDate))
                                        .collect(Collectors.toList());

                        for (Booking b : monthlyBookings) {
                                List<Payment> bPayments = paymentRepository.findByBookingId(b.getId());

                                java.math.BigDecimal bRev = bPayments.stream()
                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                                                .map(Payment::getAmount)
                                                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

                                java.math.BigDecimal bRefund = bPayments.stream()
                                                .filter(p -> p.getStatus() == Payment.PaymentStatus.REFUNDED)
                                                .map(Payment::getAmount)
                                                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

                                totalRefunds = totalRefunds.add(bRefund);

                                if (bRev.compareTo(java.math.BigDecimal.ZERO) > 0) {
                                        totalRevenue = totalRevenue.add(bRev);

                                        if (b.getHomestay() != null) {
                                                String hName = b.getHomestay().getName();
                                                homestayRevenueMonthly.put(hName,
                                                                homestayRevenueMonthly.getOrDefault(hName,
                                                                                java.math.BigDecimal.ZERO).add(bRev));
                                        }

                                        // Daily revenue - admin's commission per day
                                        java.math.BigDecimal bookingCommission = bRev
                                                        .multiply(new java.math.BigDecimal("0.1"));
                                        int day = b.getCheckInDate().getDayOfMonth();
                                        dailyRevenue.put(day,
                                                        dailyRevenue.getOrDefault(day, java.math.BigDecimal.ZERO)
                                                                        .add(bookingCommission));
                                }
                        }

                        // Admin gets 10% commission - this is what admin actually receives
                        java.math.BigDecimal commission = totalRevenue.multiply(new java.math.BigDecimal("0.1"));
                        java.math.BigDecimal netRevenue = commission; // Admin's net = commission (no refund deduction)

                        model.addAttribute("totalRevenue", totalRevenue);
                        model.addAttribute("totalRefunds", totalRefunds);
                        model.addAttribute("commission", commission);
                        model.addAttribute("netRevenue", netRevenue); // Admin receives this
                        model.addAttribute("year", year);
                        model.addAttribute("month", month);
                        model.addAttribute("homestayRevenue", homestayRevenueMonthly);
                        model.addAttribute("dailyRevenue", dailyRevenue);
                        model.addAttribute("viewType", "monthly");
                }

                return "admin/revenue/stats";
        }

        // Report management moved to AdminReportController

        @GetMapping("/reviews/reported")
        public String listReportedReviews(Model model) {
                List<Review> reviews = reviewRepository.findByIsReportedTrue();
                model.addAttribute("reviews", reviews);
                return "admin/reviews/reported";
        }

        // ========== QUẢN LÝ YÊU CẦU NÂNG CẤP ==========

        @GetMapping("/upgrade-requests")
        public String listUpgradeRequests(Model model) {
                // Fetch all requests that are NOT 'NONE' to show history (Pending, Approved,
                // Rejected)
                List<User> requests = userRepository.findByUpgradeStatusNot(User.UpgradeStatus.NONE);
                model.addAttribute("requests", requests);

                // For the sidebar badge, we still only count PENDING
                long pendingCount = userRepository.countByUpgradeStatus(User.UpgradeStatus.PENDING);
                model.addAttribute("pendingUpgradeRequests", pendingCount);

                return "admin/upgrade-requests/list";
        }

        @PostMapping("/upgrade-requests/approve/{id}")
        public String approveUpgrade(@PathVariable Long id, RedirectAttributes redirectAttributes) {
                User user = userRepository.findById(id).orElseThrow();
                user.setRole(User.Role.HOMESTAY);
                user.setUpgradeStatus(User.UpgradeStatus.APPROVED);
                userRepository.save(user);
                redirectAttributes.addFlashAttribute("message",
                                "Đã phê duyệt người dùng " + user.getUsername() + " thành Chủ Homestay.");
                return "redirect:/admin/upgrade-requests";
        }

        @PostMapping("/upgrade-requests/reject/{id}")
        public String rejectUpgrade(@PathVariable Long id, RedirectAttributes redirectAttributes) {
                User user = userRepository.findById(id).orElseThrow();
                user.setUpgradeStatus(User.UpgradeStatus.REJECTED);
                userRepository.save(user);
                redirectAttributes.addFlashAttribute("message",
                                "Đã từ chối yêu cầu của người dùng " + user.getUsername());
                return "redirect:/admin/upgrade-requests";
        }

        @PostMapping("/upgrade-requests/revoke/{id}")
        public String revokeUpgrade(@PathVariable Long id, RedirectAttributes redirectAttributes) {
                User user = userRepository.findById(id).orElseThrow();
                user.setRole(User.Role.USER);
                user.setUpgradeStatus(User.UpgradeStatus.PENDING);
                userRepository.save(user);
                redirectAttributes.addFlashAttribute("message",
                                "Đã hủy duyệt và hạ quyền người dùng " + user.getUsername() + " về USER");
                return "redirect:/admin/upgrade-requests";
        }
}
