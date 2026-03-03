package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.TreeMap;

@Controller
@RequestMapping("/homestay")
public class HomestayOwnerController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HostProfileRepository hostProfileRepository;

    private static final String[] ROOM_TYPE_COLORS = {
            "#6366f1", "#10b981", "#f59e0b", "#ef4444", "#8b5cf6",
            "#ec4899", "#06b6d4", "#f97316", "#14b8a6", "#3b82f6"
    };

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private AmenityRepository amenityRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private RoomTypeRepository roomTypeRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private com.example.demo.service.EmailService emailService;

    @Autowired
    private com.example.demo.service.FileUploadService fileUploadService;

    @Autowired
    private com.example.demo.service.BookingTaskService bookingTaskService;

    // ========== DASHBOARD ==========
    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        List<Homestay> homestays = homestayRepository.findByHost(host);
        long roomsCount = roomRepository.findByHost(host).size();

        // Calculate basic stats based on Homestays
        long totalBookings = homestays.stream()
                .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                .count();

        model.addAttribute("roomsCount", roomsCount);

        model.addAttribute("homestaysCount", homestays.size());
        model.addAttribute("totalBookings", totalBookings);

        // Calculate total revenue and refunds
        BigDecimal totalCompleted = homestays.stream()
                .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRefunded = homestays.stream()
                .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                .filter(p -> p.getStatus() == Payment.PaymentStatus.REFUNDED)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Calculate real average rating of all reviews from all homestays
        List<Review> allReviews = homestays.stream()
                .flatMap(h -> reviewRepository.findByHomestay(h).stream())
                .filter(r -> r.getRating() != null)
                .toList();

        Double avgRating = allReviews.stream()
                .mapToInt(Review::getRating)
                .average().orElse(0.0);

        model.addAttribute("revenue", totalCompleted);
        model.addAttribute("totalRefunds", totalRefunded);
        model.addAttribute("avgRating", avgRating);

        // Chart data for monthly revenue (current year)
        Map<String, BigDecimal> monthlyRevenue = new TreeMap<>();
        int currentYear = LocalDate.now().getYear();
        for (int i = 1; i <= 12; i++) {
            String monthLabel = "T" + i;
            monthlyRevenue.put(monthLabel, BigDecimal.ZERO);
        }

        homestays.stream()
                .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                .filter(b -> b.getCheckInDate().getYear() == currentYear)
                .forEach(b -> {
                    BigDecimal bRevenue = paymentRepository.findByBookingId(b.getId()).stream()
                            .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                            .map(Payment::getAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    String monthLabel = "T" + b.getCheckInDate().getMonthValue();
                    monthlyRevenue.put(monthLabel, monthlyRevenue.get(monthLabel).add(bRevenue));
                });
        model.addAttribute("monthlyRevenue", monthlyRevenue);

        // Revenue by Homestay for Pie Chart
        Map<String, BigDecimal> homestayRevenue = new HashMap<>();
        homestays.forEach(h -> {
            BigDecimal hRev = bookingRepository.findByHomestayId(h.getId()).stream()
                    .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                    .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (hRev.compareTo(BigDecimal.ZERO) > 0) {
                homestayRevenue.put(h.getName(), hRev);
            }
        });
        model.addAttribute("homestayRevenue", homestayRevenue);

        return "host/dashboard";
    }

    // ========== QUẢN LÝ HOMESTAY ==========
    @GetMapping("/homestays")
    public String listHomestays(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        List<Homestay> homestays = homestayRepository.findByHost(host);
        model.addAttribute("homestays", homestays);
        return "host/homestays/list";
    }

    @GetMapping("/manage")
    public String manageHomestays(Model model) {
        return "redirect:/homestay/homestays";
    }

    @GetMapping("/homestays/create")
    public String showCreateHomestayForm(Model model) {
        model.addAttribute("homestay", new Homestay());
        model.addAttribute("allAmenities", amenityRepository.findAll());
        return "host/homestays/create";
    }

    @PostMapping("/homestays/create")
    public String createHomestay(@ModelAttribute Homestay homestay,
            @RequestParam("imageFiles") org.springframework.web.multipart.MultipartFile[] imageFiles,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        homestay.setHost(host);
        homestay.setStatus(Homestay.HomestayStatus.INACTIVE);
        homestay.setVerificationStatus(Homestay.VerificationStatus.PENDING);

        try {
            if (imageFiles != null && imageFiles.length > 0) {
                java.util.List<String> imageUrls = new java.util.ArrayList<>();
                for (org.springframework.web.multipart.MultipartFile file : imageFiles) {
                    if (!file.isEmpty()) {
                        imageUrls.add(fileUploadService.saveFile(file));
                    }
                }
                if (!imageUrls.isEmpty()) {
                    homestay.setImages(String.join(",", imageUrls));
                }
            }
        } catch (java.io.IOException e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi lưu ảnh homestay: " + e.getMessage());
        }

        homestayRepository.save(homestay);

        redirectAttributes.addFlashAttribute("message", "Homestay đã được tạo! Đang chờ Admin xác minh.");
        return "redirect:/homestay/homestays";
    }

    @GetMapping("/homestays/edit/{id}")
    public String showEditHomestayForm(@PathVariable Long id, Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        Homestay homestay = homestayRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));

        if (!homestay.getHost().getId().equals(host.getId())) {
            return "redirect:/homestay/homestays";
        }

        model.addAttribute("homestay", homestay);
        model.addAttribute("allAmenities", amenityRepository.findAll());
        return "host/homestays/edit";
    }

    @PostMapping("/homestays/update/{id}")
    public String updateHomestay(@PathVariable Long id,
            @ModelAttribute Homestay homestayForm,
            @RequestParam(value = "imageFiles", required = false) org.springframework.web.multipart.MultipartFile[] imageFiles,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        Homestay existingHomestay = homestayRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));

        if (!existingHomestay.getHost().getId().equals(host.getId())) {
            return "redirect:/homestay/homestays";
        }

        // Cập nhật các trường được phép thay đổi
        existingHomestay.setName(homestayForm.getName());
        existingHomestay.setDescription(homestayForm.getDescription());
        existingHomestay.setAddress(homestayForm.getAddress());
        existingHomestay.setCity(homestayForm.getCity());
        existingHomestay.setDistrict(homestayForm.getDistrict());
        existingHomestay.setLatitude(homestayForm.getLatitude());
        existingHomestay.setLongitude(homestayForm.getLongitude());
        existingHomestay.setAmenities(homestayForm.getAmenities());

        try {
            if (imageFiles != null && imageFiles.length > 0) {
                java.util.List<String> imageUrls = new java.util.ArrayList<>();
                // Giữ lại ảnh cũ nếu cần, hoặc thay thế hết. Ở đây tôi sẽ cộng thêm vào.
                if (existingHomestay.getImages() != null && !existingHomestay.getImages().isEmpty()) {
                    imageUrls.addAll(java.util.Arrays.asList(existingHomestay.getImages().split(",")));
                }

                for (org.springframework.web.multipart.MultipartFile file : imageFiles) {
                    if (!file.isEmpty()) {
                        imageUrls.add(fileUploadService.saveFile(file));
                    }
                }
                if (!imageUrls.isEmpty()) {
                    existingHomestay.setImages(String.join(",", imageUrls));
                }
            }
        } catch (java.io.IOException e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi cập nhật ảnh: " + e.getMessage());
        }

        if (homestayForm.getStatus() != null) {
            existingHomestay.setStatus(homestayForm.getStatus());
        }

        homestayRepository.save(existingHomestay);

        redirectAttributes.addFlashAttribute("message", "Cập nhật Homestay thành công!");
        return "redirect:/homestay/homestays";
    }

    @PostMapping("/homestays/{id}/re-request")
    public String reRequestVerification(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        Homestay homestay = homestayRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));

        if (!homestay.getHost().getId().equals(host.getId())) {
            return "redirect:/homestay/homestays";
        }

        if (homestay.getVerificationStatus() == Homestay.VerificationStatus.REJECTED) {
            homestay.setVerificationStatus(Homestay.VerificationStatus.PENDING);
            homestay.setVerificationNotes("Yêu cầu duyệt lại từ chủ nhà: "
                    + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            homestayRepository.save(homestay);
            redirectAttributes.addFlashAttribute("message", "Đã gửi yêu cầu duyệt lại cho Admin!");
        } else {
            redirectAttributes.addFlashAttribute("error", "Chỉ có thể yêu cầu duyệt lại cho các Homestay bị từ chối.");
        }

        return "redirect:/homestay/homestays";
    }

    @PostMapping("/homestays/delete/{id}")
    public String deleteHomestay(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        Homestay homestay = homestayRepository.findById(id).orElse(null);
        if (homestay != null && homestay.getHost().getId().equals(host.getId())) {
            try {
                // Sử dụng ép buộc xoá luôn (Hard Delete)
                homestayRepository.hardDeleteById(id);
                redirectAttributes.addFlashAttribute("message", "Homestay đã được xoá vĩnh viễn!");
            } catch (Exception e) {
                redirectAttributes.addFlashAttribute("error",
                        "Không thể xoá homestay này vì đã có dữ liệu liên quan (lịch sử đặt phòng, đánh giá...)!");
            }
        }
        return "redirect:/homestay/homestays";
    }

    // ========== BOOKINGS ==========
    @GetMapping("/bookings")
    public String listBookings(Model model,
            @RequestParam(required = false) Booking.BookingStatus status,
            @RequestParam(required = false) Long homestayId) {
        // Sync bookings automatically
        bookingTaskService.autoReleaseRooms();

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        List<Homestay> homestays = homestayRepository.findByHost(host);
        List<Booking> bookings;

        if (homestayId != null) {
            bookings = bookingRepository.findByHomestayId(homestayId);
        } else {
            bookings = homestays.stream()
                    .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                    .collect(java.util.stream.Collectors.toList());
        }

        if (status != null) {
            bookings = bookings.stream()
                    .filter(b -> b.getStatus() == status)
                    .collect(java.util.stream.Collectors.toList());
        }

        model.addAttribute("bookings", bookings);
        model.addAttribute("homestays", homestays);

        // Filter statuses for the list view as requested
        List<Booking.BookingStatus> displayStatuses = java.util.Arrays.asList(
                Booking.BookingStatus.CHECKED_IN,
                Booking.BookingStatus.COMPLETED,
                Booking.BookingStatus.CANCELLED);
        model.addAttribute("statuses", displayStatuses);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedHomestayId", homestayId);

        // Map customer email to User ID for messaging
        Map<String, Long> emailToUserIdMap = new HashMap<>();
        for (Booking b : bookings) {
            if (b.getCustomer() != null && b.getCustomer().getEmail() != null) {
                userRepository.findByEmail(b.getCustomer().getEmail())
                        .ifPresent(u -> emailToUserIdMap.put(b.getCustomer().getEmail(), u.getId()));
            }
        }
        model.addAttribute("emailToUserIdMap", emailToUserIdMap);

        return "host/bookings/list";
    }

    @PostMapping("/bookings/{id}/confirm")
    public String confirmBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        booking.setStatus(Booking.BookingStatus.CONFIRMED);

        // Nếu đã thanh toán và có phòng, tự động chuyển trạng thái phòng sang BOOKED
        if (booking.isPaid() && booking.getRoom() != null) {
            Room room = booking.getRoom();
            LocalDate today = LocalDate.now();
            // Chỉ đổi sang BOOKED nếu hôm nay là ngày khách ở
            if (!today.isBefore(booking.getCheckInDate()) && today.isBefore(booking.getCheckOutDate())) {
                room.setStatus(Room.RoomStatus.BOOKED);
                roomRepository.save(room);
            }
        }

        bookingRepository.save(booking);

        // Gửi email thông báo cho khách hàng
        try {
            String to = booking.getCustomer().getEmail();
            String subject = "XÁC NHẬN ĐẶT PHÒNG THÀNH CÔNG - " + booking.getBookingCode();
            String content = String.format(
                    "Chào %s,\n\n" +
                            "Chủ nhà đã xác nhận đơn đặt phòng của bạn tại TripAI.\n\n" +
                            "CHI TIẾT ĐƠN HÀNG:\n" +
                            "------------------------------------------\n" +
                            "- Mã đặt phòng: %s\n" +
                            "- Homestay: %s\n" +
                            "- Phòng: %s\n" +
                            "- Ngày nhận phòng: %s\n" +
                            "- Ngày trả phòng: %s\n" +
                            "- Số đêm: %d\n" +
                            "- Tổng số tiền: %,.0f VND\n" +
                            "------------------------------------------\n\n" +
                            "Hẹn gặp lại bạn tại homestay!\n" +
                            "Trân trọng,\n" +
                            "Đội ngũ quản trị TripAI",
                    booking.getCustomer().getFullName(),
                    booking.getBookingCode(),
                    booking.getHomestay().getName(),
                    booking.getRoom() != null ? booking.getRoom().getRoomNumber() : "N/A",
                    booking.getCheckInDate(),
                    booking.getCheckOutDate(),
                    booking.getNumberOfNights(),
                    booking.getTotalAmount().doubleValue());
            emailService.sendMail(to, subject, content);
        } catch (Exception e) {
            System.err.println("Failed to send confirmation email from host: " + e.getMessage());
        }

        redirectAttributes.addFlashAttribute("message", "Đặt phòng đã được xác nhận!");
        return "redirect:/homestay/bookings";
    }

    @PostMapping("/bookings/{id}/reject")
    public String rejectBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));
        booking.setStatus(Booking.BookingStatus.CANCELLED);

        // Giải phóng phòng nếu đơn bị hủy
        if (booking.getRoom() != null) {
            Room room = booking.getRoom();
            room.setStatus(Room.RoomStatus.AVAILABLE);
            roomRepository.save(room);
        }

        bookingRepository.save(booking);

        // Gửi email thông báo hủy cho khách hàng
        try {
            String to = booking.getCustomer().getEmail();
            String subject = "Đơn đặt phòng " + booking.getBookingCode() + " đã bị từ chối/hủy";
            String content = String.format(
                    "Chào %s,\n\n" +
                            "Rất tiếc, đơn đặt phòng của bạn tại %s đã bị từ chối hoặc hủy bởi chủ nhà.\n\n" +
                            "Chi tiết đơn hàng:\n" +
                            "- Mã đặt phòng: %s\n" +
                            "- Trạng thái: Đã hủy\n\n" +
                            "Nếu bạn đã thanh toán, số tiền sẽ được hoàn trả theo chính sách của hệ thống. Vui lòng liên hệ với chúng tôi nếu cần hỗ trợ.\n"
                            +
                            "Trân trọng,\n" +
                            "TripAI Team",
                    booking.getCustomer().getFullName(),
                    booking.getHomestay().getName(),
                    booking.getBookingCode());
            emailService.sendMail(to, subject, content);
        } catch (Exception e) {
            System.err.println("Failed to send rejection email from host: " + e.getMessage());
        }

        redirectAttributes.addFlashAttribute("message", "Đặt phòng đã bị từ chối!");
        return "redirect:/homestay/bookings";
    }

    @GetMapping("/bookings/edit/{id}")
    public String showEditBookingForm(@PathVariable Long id, Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));

        if (!booking.getHomestay().getHost().getId().equals(host.getId())) {
            return "redirect:/homestay/bookings";
        }

        List<Room> availableRooms = roomRepository.findByHost(host).stream()
                .filter(r -> r.getHomestay().getId().equals(booking.getHomestay().getId()))
                .filter(r -> r.getStatus() == Room.RoomStatus.AVAILABLE
                        || (booking.getRoom() != null && r.getId().equals(booking.getRoom().getId())))
                .collect(java.util.stream.Collectors.toList());

        model.addAttribute("booking", booking);
        model.addAttribute("rooms", availableRooms);
        model.addAttribute("statuses", Booking.BookingStatus.values());
        return "host/bookings/edit";
    }

    @PostMapping("/bookings/update/{id}")
    public String updateBooking(@PathVariable Long id,
            @RequestParam(required = false) Long roomId,
            @RequestParam Booking.BookingStatus status,
            @RequestParam(required = false) Boolean paid,
            RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id).orElseThrow();

        // Cập nhật phòng
        if (roomId != null) {
            Room room = roomRepository.findById(roomId).orElseThrow();
            booking.setRoom(room);
        } else {
            booking.setRoom(null);
        }

        booking.setStatus(status);

        // Xử lý trạng thái thanh toán
        if (paid != null && paid) {
            boolean alreadyPaid = booking.getPayments() != null &&
                    booking.getPayments().stream().anyMatch(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED);

            if (!alreadyPaid) {
                Payment payment = new Payment();
                payment.setBooking(booking);
                payment.setAmount(booking.getTotalAmount());
                payment.setMethod(Payment.PaymentMethod.CASH);
                payment.setStatus(Payment.PaymentStatus.COMPLETED);
                payment.setPaymentDate(LocalDateTime.now());
                paymentRepository.save(payment);

                // Cần reload lại booking để isPaid() trả về true ngay lập tức
                booking = bookingRepository.findById(id).orElseThrow();
                booking.setStatus(status); // Đảm bảo status vẫn đúng sau khi reload
            }
        }

        // QUY TẮC MỚI: Nếu Đã xác nhận + Đã thanh toán -> chuyển phòng sang BOOKED
        if (booking.getStatus() == Booking.BookingStatus.CONFIRMED && booking.isPaid() && booking.getRoom() != null) {
            Room room = booking.getRoom();
            LocalDate today = LocalDate.now();
            if (!today.isBefore(booking.getCheckInDate()) && today.isBefore(booking.getCheckOutDate())) {
                room.setStatus(Room.RoomStatus.BOOKED);
                roomRepository.save(room);
            } else {
                // Nếu không phải hôm nay, trả về AVAILABLE (trừ khi có booking khác chiếm -
                // sync sẽ lo)
                room.setStatus(Room.RoomStatus.AVAILABLE);
                roomRepository.save(room);
            }
        }
        // Nếu chuyển sang trạng thái Hủy -> giải phóng phòng
        else if (booking.getStatus() == Booking.BookingStatus.CANCELLED && booking.getRoom() != null) {
            Room room = booking.getRoom();
            room.setStatus(Room.RoomStatus.AVAILABLE);
            roomRepository.save(room);
        }

        bookingRepository.save(booking);
        redirectAttributes.addFlashAttribute("message", "Cập nhật đặt phòng thành công!");
        return "redirect:/homestay/bookings";
    }

    @GetMapping("/bookings/{id}")
    public String viewBooking(@PathVariable Long id, Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));

        // Kiểm tra quyền (booking phải thuộc homestay của host)
        if (!booking.getHomestay().getHost().getId().equals(host.getId())) {
            return "redirect:/homestay/bookings";
        }

        model.addAttribute("booking", booking);
        return "host/bookings/detail";
    }

    @PostMapping("/bookings/{id}/checkin")
    public String checkIn(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));

        booking.setStatus(Booking.BookingStatus.CHECKED_IN);
        booking.setCheckInTime(java.time.LocalDateTime.now());
        bookingRepository.save(booking);

        // Tự động chuyển trạng thái phòng sang BOOKED nếu có phòng
        if (booking.getRoom() != null) {
            Room room = booking.getRoom();
            LocalDate today = LocalDate.now();
            // Check-in thường là ngày hôm nay, nhưng cứ check cho chắc
            if (!today.isBefore(booking.getCheckInDate()) && today.isBefore(booking.getCheckOutDate())) {
                room.setStatus(Room.RoomStatus.BOOKED);
                roomRepository.save(room);
            }
        }

        redirectAttributes.addFlashAttribute("message", "Đã xác nhận khách Check-in!");
        return "redirect:/homestay/bookings";
    }

    @PostMapping("/bookings/{id}/checkout")
    public String checkOut(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));

        booking.setStatus(Booking.BookingStatus.COMPLETED);
        booking.setCheckOutTime(java.time.LocalDateTime.now());
        bookingRepository.save(booking);

        // Tự động chuyển trạng thái phòng sang AVAILABLE nếu khách check-out
        if (booking.getRoom() != null) {
            Room room = booking.getRoom();
            room.setStatus(Room.RoomStatus.AVAILABLE);
            roomRepository.save(room);
        }

        redirectAttributes.addFlashAttribute("message", "Đã xác nhận khách Check-out! Đặt phòng hoàn tất.");
        return "redirect:/homestay/bookings";
    }

    @PostMapping("/bookings/{id}/hard-delete")
    @Transactional
    public String hardDeleteBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            Booking booking = bookingRepository.findByIdIgnoreSoftDelete(id)
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));

            // 1. Xóa các bản ghi liên quan trước để tránh lỗi Foreign Key
            paymentRepository.hardDeleteByBookingId(id);
            reviewRepository.hardDeleteByBookingId(id);
            messageRepository.hardDeleteByBookingId(id);

            // 2. Xóa cứng booking khỏi database
            bookingRepository.hardDeleteById(id);

            redirectAttributes.addFlashAttribute("message", "Đã xóa vĩnh viễn đặt phòng #" + booking.getBookingCode());
        } catch (Exception e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("error",
                    "Không thể xóa vĩnh viễn đặt phòng này do có dữ liệu liên quan!");
        }
        return "redirect:/homestay/bookings";
    }

    // ========== REVIEWS ==========
    @GetMapping("/reviews")
    public String listReviews(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        List<Homestay> homestays = homestayRepository.findByHost(host);
        List<Review> reviews = homestays.stream()
                .flatMap(h -> reviewRepository.findByHomestay(h).stream())
                .collect(java.util.stream.Collectors.toList());

        model.addAttribute("reviews", reviews);
        return "host/reviews/list";
    }

    @PostMapping("/reviews/{id}/respond")
    public String respondToReview(@PathVariable Long id,
            @RequestParam String response,
            RedirectAttributes redirectAttributes) {
        Review review = reviewRepository.findById(id).orElseThrow();
        review.setHostResponse(response);
        review.setHostResponseAt(LocalDateTime.now());
        reviewRepository.save(review);
        redirectAttributes.addFlashAttribute("message", "Đã gửi phản hồi đánh giá!");
        return "redirect:/homestay/reviews";
    }

    // ========== REVENUE ==========
    @GetMapping("/revenue")
    public String revenueStats(Model model,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false, defaultValue = "monthly") String viewType) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        List<Homestay> homestays = homestayRepository.findByHost(host);

        if ("all".equals(viewType)) {
            // All-time statistics
            BigDecimal totalRevenue = BigDecimal.ZERO;
            BigDecimal totalRefunds = BigDecimal.ZERO;
            Map<String, BigDecimal> homestayRevenueAll = new HashMap<>();
            Map<String, BigDecimal> monthlyTrend = new TreeMap<>(); // Key: "yyyy-MM"

            for (Homestay h : homestays) {
                List<Booking> hBookings = bookingRepository.findByHomestayId(h.getId());
                BigDecimal hRevTotal = BigDecimal.ZERO;

                for (Booking b : hBookings) {
                    List<Payment> bPayments = paymentRepository.findByBookingId(b.getId());

                    BigDecimal bRev = bPayments.stream()
                            .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                            .map(Payment::getAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal bRefund = bPayments.stream()
                            .filter(p -> p.getStatus() == Payment.PaymentStatus.REFUNDED)
                            .map(Payment::getAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    totalRefunds = totalRefunds.add(bRefund);

                    if (bRev.compareTo(BigDecimal.ZERO) > 0) {
                        hRevTotal = hRevTotal.add(bRev);
                        totalRevenue = totalRevenue.add(bRev);

                        // Monthly trend
                        String monthKey = b.getCheckInDate().getYear() + "-"
                                + String.format("%02d", b.getCheckInDate().getMonthValue());
                        monthlyTrend.put(monthKey, monthlyTrend.getOrDefault(monthKey, BigDecimal.ZERO).add(bRev));
                    }
                }
                if (hRevTotal.compareTo(BigDecimal.ZERO) > 0) {
                    homestayRevenueAll.put(h.getName(), hRevTotal);
                }
            }

            BigDecimal commission = totalRevenue.multiply(new BigDecimal("0.1"));
            BigDecimal netRevenue = totalRevenue.subtract(commission);

            model.addAttribute("totalRevenue", totalRevenue);
            model.addAttribute("totalRefunds", totalRefunds);
            model.addAttribute("commission", commission);
            model.addAttribute("netRevenue", netRevenue);
            model.addAttribute("homestayRevenue", homestayRevenueAll);
            model.addAttribute("monthlyTrend", monthlyTrend);
            model.addAttribute("viewType", "all");

        } else {
            // Current monthly logic
            if (year == null)
                year = LocalDateTime.now().getYear();
            if (month == null)
                month = LocalDateTime.now().getMonthValue();

            LocalDateTime startDate = LocalDateTime.of(year, month, 1, 0, 0);
            LocalDateTime endDate = startDate.plusMonths(1).minusSeconds(1);

            // Previous month for growth calculation
            LocalDateTime prevMonthStart = startDate.minusMonths(1);
            LocalDateTime prevMonthEnd = startDate.minusSeconds(1);

            BigDecimal totalRevenue = homestays.stream()
                    .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                    .filter(b -> b.getCheckInDate().atStartOfDay().isAfter(startDate.minusNanos(1)) &&
                            b.getCheckInDate().atStartOfDay().isBefore(endDate.plusNanos(1)))
                    .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                    .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal prevMonthRevenue = homestays.stream()
                    .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                    .filter(b -> b.getCheckInDate().atStartOfDay().isAfter(prevMonthStart.minusNanos(1)) &&
                            b.getCheckInDate().atStartOfDay().isBefore(prevMonthEnd.plusNanos(1)))
                    .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                    .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Calculate growth percentage
            double growthPercent = 0.0;
            if (prevMonthRevenue.compareTo(BigDecimal.ZERO) > 0) {
                growthPercent = totalRevenue.subtract(prevMonthRevenue)
                        .divide(prevMonthRevenue, 4, java.math.RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100")).doubleValue();
            } else if (totalRevenue.compareTo(BigDecimal.ZERO) > 0) {
                growthPercent = 100.0;
            }

            BigDecimal totalRefunds = homestays.stream()
                    .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                    .filter(b -> b.getCheckInDate().atStartOfDay().isAfter(startDate.minusNanos(1)) &&
                            b.getCheckInDate().atStartOfDay().isBefore(endDate.plusNanos(1)))
                    .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                    .filter(p -> p.getStatus() == Payment.PaymentStatus.REFUNDED)
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal commission = totalRevenue.multiply(new BigDecimal("0.1"));
            BigDecimal netRevenue = totalRevenue.subtract(commission);

            model.addAttribute("totalRevenue", totalRevenue);
            model.addAttribute("totalRefunds", totalRefunds);
            model.addAttribute("commission", commission);
            model.addAttribute("netRevenue", netRevenue);
            model.addAttribute("growthPercent", growthPercent);
            model.addAttribute("year", year);
            model.addAttribute("month", month);
            model.addAttribute("viewType", "monthly");

            // Daily revenue for the chart
            Map<Integer, BigDecimal> dailyRevenue = new TreeMap<>();
            int daysInMonth = startDate.toLocalDate().lengthOfMonth();
            for (int i = 1; i <= daysInMonth; i++) {
                dailyRevenue.put(i, BigDecimal.ZERO);
            }

            final LocalDateTime sDate = startDate;
            final LocalDateTime eDate = endDate;

            homestays.stream()
                    .flatMap(h -> bookingRepository.findByHomestayId(h.getId()).stream())
                    .filter(b -> !b.getCheckInDate().atStartOfDay().isBefore(sDate) &&
                            !b.getCheckInDate().atStartOfDay().isAfter(eDate))
                    .forEach(b -> {
                        BigDecimal bRevenue = paymentRepository.findByBookingId(b.getId()).stream()
                                .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                                .map(Payment::getAmount)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        int day = b.getCheckInDate().getDayOfMonth();
                        dailyRevenue.put(day, dailyRevenue.get(day).add(bRevenue));
                    });
            model.addAttribute("dailyRevenue", dailyRevenue);

            // Revenue by Homestay for Pie Chart (Specific month)
            Map<String, BigDecimal> homestayRevenuePeriod = new HashMap<>();
            homestays.forEach(h -> {
                BigDecimal hRev = bookingRepository.findByHomestayId(h.getId()).stream()
                        .filter(b -> !b.getCheckInDate().atStartOfDay().isBefore(sDate) &&
                                !b.getCheckInDate().atStartOfDay().isAfter(eDate))
                        .flatMap(b -> paymentRepository.findByBookingId(b.getId()).stream())
                        .filter(p -> p.getStatus() == Payment.PaymentStatus.COMPLETED)
                        .map(Payment::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (hRev.compareTo(BigDecimal.ZERO) > 0) {
                    homestayRevenuePeriod.put(h.getName(), hRev);
                }
            });
            model.addAttribute("homestayRevenue", homestayRevenuePeriod);
        }

        model.addAttribute("activeMenu", "revenue");
        return "host/revenue/stats";
    }

    // ========== PROFILE ==========
    @GetMapping("/profile")
    public String viewProfile(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        HostProfile profile = hostProfileRepository.findByUser(host)
                .orElse(new HostProfile());
        profile.setUser(host);

        model.addAttribute("profile", profile);
        model.addAttribute("user", host);
        return "host/profile/view";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@ModelAttribute HostProfile profile,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) org.springframework.web.multipart.MultipartFile avatarFile,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User host = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy host"));

        // Cập nhật thông tin User
        if (fullName != null && !fullName.trim().isEmpty())
            host.setFullName(fullName);
        if (phone != null && !phone.trim().isEmpty())
            host.setPhone(phone);
        userRepository.save(host);

        HostProfile existingProfile = hostProfileRepository.findByUser(host)
                .orElse(new HostProfile());

        // Map fields from the form (profile) to existingProfile to avoid losing fields
        // not in form
        existingProfile.setBio(profile.getBio());

        try {
            if (avatarFile != null && !avatarFile.isEmpty()) {
                String avatarUrl = fileUploadService.saveFile(avatarFile);
                existingProfile.setAvatar(avatarUrl);
            }
        } catch (java.io.IOException e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi lưu avatar: " + e.getMessage());
        }

        existingProfile.setAddress(profile.getAddress());
        existingProfile.setDateOfBirth(profile.getDateOfBirth());
        existingProfile.setBankName(profile.getBankName());
        existingProfile.setBankAccountNumber(profile.getBankAccountNumber());
        existingProfile.setBankAccountHolder(profile.getBankAccountHolder());
        existingProfile.setTaxCode(profile.getTaxCode());
        existingProfile.setIdCard(profile.getIdCard());

        existingProfile.setUser(host);
        hostProfileRepository.save(existingProfile);

        redirectAttributes.addFlashAttribute("message", "Thông tin hồ sơ đã được cập nhật!");
        return "redirect:/homestay/profile";
    }

    // ========== QUẢN LÝ PHÒNG ==========
    @GetMapping("/rooms")
    @Transactional
    public String listRooms(@RequestParam(required = false) Long homestayId, Model model) {
        // Sync bookings automatically
        bookingTaskService.autoReleaseRooms();

        User host = getCurrentUser();
        List<Homestay> myHomestays = homestayRepository.findByHost(host);

        // --- SYNC LOGIC: Đảm bảo trạng thái phòng khớp với các đặt phòng hiện tại ---
        try {
            LocalDate today = LocalDate.now();
            List<Room> allHostRooms = roomRepository.findByHost(host);

            for (Room r : allHostRooms) {
                // Tìm xem có booking nào đang "chiếm" phòng này HÔM NAY không
                // Điều kiện chiếm:
                // 1. Trạng thái là CONFIRMED hoặc CHECKED_IN
                // 2. Đã thanh toán (thanh toán đủ)
                // 3. Ngày hiện tại nằm trong khoảng [Ngày nhận phòng, Ngày trả phòng)

                boolean isOccupiedNow = bookingRepository.findByHomestayId(r.getHomestay().getId()).stream()
                        .filter(b -> b.getRoom() != null && b.getRoom().getId().equals(r.getId()))
                        .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED
                                || b.getStatus() == Booking.BookingStatus.CHECKED_IN)
                        .filter(b -> !today.isBefore(b.getCheckInDate()) && today.isBefore(b.getCheckOutDate()))
                        .anyMatch(b -> paymentRepository.existsByBookingIdAndStatus(b.getId(),
                                Payment.PaymentStatus.COMPLETED));

                if (isOccupiedNow) {
                    if (r.getStatus() != Room.RoomStatus.BOOKED) {
                        r.setStatus(Room.RoomStatus.BOOKED);
                        roomRepository.saveAndFlush(r);
                    }
                } else {
                    // Nếu KHÔNG có ai thuê hôm nay, phòng phải là TRỐNG (AVAILABLE)
                    // (Chỉ đổi nếu đang ở trạng thái BOOKED, tránh đổi nếu đang
                    // MAINTENANCE/CLEANING)
                    if (r.getStatus() == Room.RoomStatus.BOOKED) {
                        r.setStatus(Room.RoomStatus.AVAILABLE);
                        roomRepository.saveAndFlush(r);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Lỗi tổng quát khi đồng bộ: " + e.getMessage());
        }
        // --------------------------------------------------------------------------
        // --------------------------------------------------------------------------

        List<Room> myRooms;
        if (homestayId != null) {
            myRooms = roomRepository.findByHost(host).stream()
                    .filter(r -> r.getHomestay().getId().equals(homestayId))
                    .toList();
            model.addAttribute("selectedHomestayId", homestayId);
        } else {
            myRooms = roomRepository.findByHost(host);
        }

        // DEBUG: Log existing room statuses
        System.out.println("--- DEBUG ROOM STATUSES ---");
        for (Room r : myRooms) {
            System.out.println("Room: " + r.getRoomNumber() + ", Status: " + r.getStatus());
        }
        System.out.println("---------------------------");

        model.addAttribute("rooms", myRooms);
        model.addAttribute("homestays", myHomestays);
        return "host/rooms/list";
    }

    @PostMapping("/rooms/{id}/maintenance")
    public String toggleMaintenance(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Room room = roomRepository.findById(id).orElseThrow(() -> new RuntimeException("Phòng không tồn tại"));

        if (room.getStatus() == Room.RoomStatus.MAINTENANCE) {
            room.setStatus(Room.RoomStatus.AVAILABLE);
            redirectAttributes.addFlashAttribute("success", "Phòng " + room.getName() + " đã sẵn sàng đón khách.");
        } else if (room.getStatus() == Room.RoomStatus.AVAILABLE) {
            room.setStatus(Room.RoomStatus.MAINTENANCE);
            redirectAttributes.addFlashAttribute("success",
                    "Phòng " + room.getName() + " đã chuyển sang trạng thái bảo trì.");
        } else {
            redirectAttributes.addFlashAttribute("error", "Không thể chuyển trạng thái khi phòng đang có khách.");
        }

        roomRepository.save(room);
        return "redirect:/homestay/rooms";
    }

    @GetMapping("/rooms/create")
    public String showCreateRoomForm(@RequestParam(required = false) Long homestayId, Model model) {
        User host = getCurrentUser();
        List<Homestay> myHomestays = homestayRepository.findByHost(host);
        List<RoomType> allTypes = roomTypeRepository.findAll();

        Room room = new Room();
        if (homestayId != null) {
            homestayRepository.findById(homestayId).ifPresent(room::setHomestay);
        }
        model.addAttribute("room", room);
        model.addAttribute("homestays", myHomestays);
        model.addAttribute("roomTypes", allTypes);
        return "host/rooms/form";
    }

    @GetMapping("/rooms/edit/{id}")
    public String showEditRoomForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        User host = getCurrentUser();
        Room room = roomRepository.findById(id).orElse(null);

        if (room == null || !room.getHomestay().getHost().getId().equals(host.getId())) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy phòng hoặc bạn không có quyền chỉnh sửa!");
            return "redirect:/homestay/rooms";
        }

        List<Homestay> myHomestays = homestayRepository.findByHost(host);
        List<RoomType> allTypes = roomTypeRepository.findAll();
        model.addAttribute("room", room);
        model.addAttribute("homestays", myHomestays);
        model.addAttribute("roomTypes", allTypes);
        return "host/rooms/form";
    }

    @PostMapping("/rooms/save")
    public String saveRoom(@ModelAttribute Room room, RedirectAttributes redirectAttributes) {
        User host = getCurrentUser();

        if (room.getHomestay() == null || room.getHomestay().getId() == null) {
            redirectAttributes.addFlashAttribute("error", "Dữ liệu homestay không hợp lệ!");
            return "redirect:/homestay/rooms";
        }

        Homestay homestay = homestayRepository.findById(room.getHomestay().getId()).orElse(null);
        if (homestay == null || !homestay.getHost().getId().equals(host.getId())) {
            redirectAttributes.addFlashAttribute("error", "Thao tác không hợp lệ!");
            return "redirect:/homestay/rooms";
        }

        if (room.getRoomNumber() == null || room.getRoomNumber().trim().isEmpty()) {
            room.setRoomNumber(room.getName());
        }

        // Kiểm tra trùng lặp room number trong cùng homestay
        boolean isDuplicate = (room.getId() == null)
                ? roomRepository.existsByRoomNumberAndHomestayId(room.getRoomNumber(), homestay.getId())
                : roomRepository.existsByRoomNumberAndHomestayIdAndIdNot(room.getRoomNumber(), homestay.getId(),
                        room.getId());

        if (isDuplicate) {
            redirectAttributes.addFlashAttribute("error",
                    "Số phòng '" + room.getRoomNumber() + "' đã tồn tại trong homestay này!");
            return "redirect:/homestay/rooms"
                    + (room.getId() == null ? "/create?homestayId=" + homestay.getId() : "/edit/" + room.getId());
        }

        try {
            roomRepository.save(room);
            redirectAttributes.addFlashAttribute("success", "Đã lưu thông tin phòng thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi: " + e.getMessage());
        }
        return "redirect:/homestay/rooms";
    }

    @PostMapping("/rooms/delete/{id}")
    public String deleteRoom(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        User host = getCurrentUser();
        Room room = roomRepository.findById(id).orElse(null);

        if (room == null || !room.getHomestay().getHost().getId().equals(host.getId())) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy phòng hoặc bạn không có quyền xóa!");
            return "redirect:/homestay/rooms";
        }

        try {
            // Xóa vĩnh viễn
            roomRepository.delete(room);
            redirectAttributes.addFlashAttribute("success", "Đã xóa vĩnh viễn phòng thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa phòng: " + e.getMessage());
        }
        return "redirect:/homestay/rooms";
    }

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));
    }
}
