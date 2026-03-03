package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;

@Controller
public class HomeController {

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private PromotionRepository promotionRepository;

    @GetMapping("/dashboard")
    public String dashboard(org.springframework.security.core.Authentication auth) {
        if (auth == null || !auth.isAuthenticated())
            return "redirect:/login";
        String role = auth.getAuthorities().stream()
                .findFirst().map(a -> a.getAuthority()).orElse("");

        if (role.equals("ROLE_ADMIN"))
            return "redirect:/admin/dashboard";
        if (role.equals("ROLE_HOMESTAY"))
            return "redirect:/homestay/dashboard";
        return "redirect:/";
    }

    // ========== TRANG CHỦ ==========

    @GetMapping("/")
    public String home(Model model) {
        // Homestay nổi bật (Chỉ lấy con cái đã duyệt và đang hoạt động)
        List<Homestay> featuredHomestays = homestayRepository.findByIsFeaturedTrue().stream()
                .filter(h -> h.getStatus() == Homestay.HomestayStatus.ACTIVE &&
                        h.getVerificationStatus() == Homestay.VerificationStatus.VERIFIED)
                .collect(Collectors.toList());

        // Homestay mới nhất
        List<Homestay> latestHomestays = homestayRepository.findAll().stream()
                .filter(h -> h.getStatus() == Homestay.HomestayStatus.ACTIVE &&
                        h.getVerificationStatus() == Homestay.VerificationStatus.VERIFIED)
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(6)
                .collect(Collectors.toList());

        // Homestay đánh giá cao
        List<Homestay> topRatedHomestays = homestayRepository.findAll().stream()
                .filter(h -> h.getStatus() == Homestay.HomestayStatus.ACTIVE &&
                        h.getVerificationStatus() == Homestay.VerificationStatus.VERIFIED &&
                        h.getAverageRating() != null && h.getAverageRating() >= 4.0)
                .sorted((a, b) -> Double.compare(b.getAverageRating(), a.getAverageRating()))
                .limit(6)
                .collect(Collectors.toList());

        model.addAttribute("featuredHomestays", featuredHomestays);
        model.addAttribute("latestHomestays", latestHomestays);
        model.addAttribute("topRatedHomestays", topRatedHomestays);

        return "home/index";
    }

    // ========== DANH SÁCH HOMESTAY ========== (Public List)
    @GetMapping("/homestays")
    public String listHomestays(Model model) {
        // Just return all active homestays or redirect to search with no params
        List<Homestay> homestays = homestayRepository.findAll().stream()
                .filter(h -> h.getStatus() == Homestay.HomestayStatus.ACTIVE &&
                        h.getVerificationStatus() == Homestay.VerificationStatus.VERIFIED)
                .collect(Collectors.toList());
        model.addAttribute("homestays", homestays);
        return "home/search"; // Reuse search view which likely has list capability
    }

    @GetMapping("/about")
    public String about() {
        return "home/about";
    }

    @GetMapping("/404")
    public String error404() {
        return "error/404";
    }

    @GetMapping("/403")
    public String error403() {
        return "error/403";
    }

    // ========== TÌM KIẾM HOMESTAY ==========

    @GetMapping("/search")
    public String search(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Boolean featuredOnly,
            @RequestParam(required = false, defaultValue = "default") String sortBy,
            Model model) {

        // Get all active and verified homestays
        List<Homestay> homestays = homestayRepository.findAll().stream()
                .filter(h -> h.getStatus() == Homestay.HomestayStatus.ACTIVE &&
                        h.getVerificationStatus() == Homestay.VerificationStatus.VERIFIED)
                .collect(Collectors.toList());

        // Filter by keyword
        if (keyword != null && !keyword.trim().isEmpty()) {
            String lowerKeyword = keyword.toLowerCase();
            homestays = homestays.stream()
                    .filter(h -> h.getName().toLowerCase().contains(lowerKeyword) ||
                            (h.getDescription() != null && h.getDescription().toLowerCase().contains(lowerKeyword)) ||
                            (h.getCity() != null && h.getCity().toLowerCase().contains(lowerKeyword)))
                    .collect(Collectors.toList());
        }

        // Filter by city
        if (city != null && !city.trim().isEmpty()) {
            homestays = homestays.stream()
                    .filter(h -> h.getCity() != null && h.getCity().equalsIgnoreCase(city))
                    .collect(Collectors.toList());
        }

        // Filter by rating
        if (minRating != null) {
            homestays = homestays.stream()
                    .filter(h -> h.getAverageRating() != null && h.getAverageRating() >= minRating)
                    .collect(Collectors.toList());
        }

        // Filter by featured
        if (featuredOnly != null && featuredOnly) {
            homestays = homestays.stream()
                    .filter(h -> h.getIsFeatured() != null && h.getIsFeatured())
                    .collect(Collectors.toList());
        }

        // Sort results
        if ("price_asc".equals(sortBy)) {
            homestays.sort((h1, h2) -> {
                BigDecimal price1 = getMinRoomPrice(h1.getId());
                BigDecimal price2 = getMinRoomPrice(h2.getId());
                return price1.compareTo(price2);
            });
        } else if ("price_desc".equals(sortBy)) {
            homestays.sort((h1, h2) -> {
                BigDecimal price1 = getMinRoomPrice(h1.getId());
                BigDecimal price2 = getMinRoomPrice(h2.getId());
                return price2.compareTo(price1);
            });
        } else if ("rating".equals(sortBy)) {
            homestays.sort((h1, h2) -> {
                Double rating1 = h1.getAverageRating() != null ? h1.getAverageRating() : 0.0;
                Double rating2 = h2.getAverageRating() != null ? h2.getAverageRating() : 0.0;
                return rating2.compareTo(rating1);
            });
        }

        model.addAttribute("homestays", homestays);
        model.addAttribute("keyword", keyword);
        model.addAttribute("city", city);
        model.addAttribute("minRating", minRating);
        model.addAttribute("featuredOnly", featuredOnly);
        model.addAttribute("sortBy", sortBy);

        return "home/search";
    }

    // Helper method to get minimum room price for a homestay
    private BigDecimal getMinRoomPrice(Long homestayId) {
        List<Room> rooms = roomRepository.findByHomestayId(homestayId);
        if (rooms == null || rooms.isEmpty())
            return BigDecimal.ZERO;

        return rooms.stream()
                .map(Room::getPrice)
                .filter(p -> p != null)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    // ========== CHI TIẾT HOMESTAY ==========

    @GetMapping("/homestays/{id}")
    public String homestayDetail(@PathVariable Long id, Model model) {
        Homestay homestay = homestayRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));

        // Tăng lượt xem
        Long currentViews = homestay.getViewCount() != null ? homestay.getViewCount() : 0L;
        homestay.setViewCount(currentViews + 1);
        homestayRepository.save(homestay);

        // Unescape description in case of double-escaping from database
        if (homestay.getDescription() != null) {
            homestay.setDescription(org.springframework.web.util.HtmlUtils.htmlUnescape(homestay.getDescription()));
        }

        List<Review> reviews = reviewRepository.findByHomestay(homestay);

        model.addAttribute("homestay", homestay);
        model.addAttribute("reviews", reviews);

        return "home/homestay-detail";
    }

    // ========== ĐẶT PHÒNG ==========

    @GetMapping("/homestays/{id}/book")
    @Transactional(readOnly = true)
    public String showBookingForm(@PathVariable Long id,
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut,
            @RequestParam(required = false) Long roomId,
            org.springframework.security.core.Authentication auth,
            Model model) {
        try {
            Homestay homestay = homestayRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));

            List<Room> rooms = roomRepository.findByHomestayId(id);
            if (rooms == null)
                rooms = java.util.Collections.emptyList();

            List<RoomType> roomTypes = rooms.stream()
                    .map(Room::getRoomType)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());

            User currentUser = null;
            if (auth != null && auth.isAuthenticated()) {
                currentUser = userRepository.findByUsername(auth.getName()).orElse(null);
            }

            List<Promotion> promotions = promotionRepository.findByHomestayIdOrCreatedByRole(id, User.Role.ADMIN);

            Room selectedRoom = null;
            if (roomId != null) {
                selectedRoom = roomRepository.findById(roomId).orElse(null);
            }

            model.addAttribute("homestay", homestay);
            model.addAttribute("rooms", rooms);
            model.addAttribute("roomTypes", roomTypes);
            model.addAttribute("promotions", promotions);
            model.addAttribute("checkIn", checkIn != null ? checkIn : "");
            model.addAttribute("checkOut", checkOut != null ? checkOut : "");
            model.addAttribute("selectedRoom", selectedRoom);
            model.addAttribute("booking", new Booking());
            model.addAttribute("currentUser", currentUser);

            return "home/booking-form";
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }

    @PostMapping("/homestays/{id}/book")
    public String createBooking(@PathVariable("id") Long homestayId,
            @ModelAttribute Booking booking,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) Long promotionId,
            @RequestParam(required = false) String customerEmail,
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) String customerPhone,
            org.springframework.security.core.Authentication auth,
            RedirectAttributes redirectAttributes) {

        if (startDate == null || startDate.isEmpty() || endDate == null || endDate.isEmpty() || roomId == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng chọn đầy đủ ngày nhận/trả phòng và loại phòng!");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + (startDate != null ? startDate : "")
                    + "&checkOut=" + (endDate != null ? endDate : "");
        }

        Homestay homestay = homestayRepository.findById(homestayId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy homestay"));

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng"));

        // Kiểm tra phòng có trống không với logic parse an toàn
        LocalDate checkInDate = parseDateSafe(startDate);
        LocalDate checkOutDate = parseDateSafe(endDate);

        if (checkInDate == null || checkOutDate == null) {
            redirectAttributes.addFlashAttribute("error", "Định dạng ngày không hợp lệ!");
            return "redirect:/homestays/" + homestayId + "/book";
        }

        // Validation: Không cho đặt ngày quá khứ
        LocalDate today = LocalDate.now();
        if (checkInDate.isBefore(today)) {
            redirectAttributes.addFlashAttribute("error", "Ngày nhận phòng không được nhỏ hơn ngày hiện tại!");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + startDate + "&checkOut=" + endDate;
        }

        if (checkOutDate.isBefore(checkInDate) || checkOutDate.isEqual(checkInDate)) {
            redirectAttributes.addFlashAttribute("error", "Ngày trả phòng phải sau ngày nhận phòng!");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + startDate + "&checkOut=" + endDate;
        }

        // 1. Xác định customer trước để kiểm tra trùng lặp
        Customer customer = null;
        if (customerEmail != null && !customerEmail.isEmpty()) {
            customer = customerRepository.findByEmail(customerEmail)
                    .stream().findFirst().orElse(new Customer());
            customer.setEmail(customerEmail);
            customer.setFullName(customerName);
            customer.setPhone(customerPhone);
            customerRepository.save(customer);
        } else if (auth != null && auth.isAuthenticated()) {
            User user = userRepository.findByUsername(auth.getName()).orElse(null);
            if (user != null) {
                customer = customerRepository.findByEmail(user.getEmail())
                        .stream().findFirst().orElse(new Customer());
                customer.setEmail(user.getEmail());
                customer.setFullName(user.getFullName());
                customer.setPhone(user.getPhone());
                customerRepository.save(customer);
            }
        }

        if (customer == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng nhập đầy đủ thông tin khách hàng!");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + startDate + "&checkOut=" + endDate;
        }

        // 2. KIỂM TRA TRÙNG LẶP CHO CHÍNH USER NÀY (Nếu đã có đơn PENDING cùng
        // ngày/phòng -> đi thanh toán luôn)
        List<Booking> existingBookings = bookingRepository.findByCustomerId(customer.getId()).stream()
                .filter(b -> b.getRoom() != null && b.getRoom().getId().equals(roomId))
                .filter(b -> b.getCheckInDate().equals(checkInDate) && b.getCheckOutDate().equals(checkOutDate))
                .filter(b -> b.getStatus() == Booking.BookingStatus.PENDING)
                .collect(java.util.stream.Collectors.toList());

        if (!existingBookings.isEmpty()) {
            Booking existingBooking = existingBookings.get(0);
            return "redirect:/payment/momo?bookingId=" + existingBooking.getId();
        }

        // 3. KIỂM TRA XUNG ĐỘT VỚI CÁC ĐƠN KHÁC
        List<Booking> conflictingBookings = bookingRepository.findConflictingBookingsByRoom(
                roomId, checkInDate, checkOutDate,
                List.of(Booking.BookingStatus.CANCELLED, Booking.BookingStatus.COMPLETED));

        if (!conflictingBookings.isEmpty()) {
            redirectAttributes.addFlashAttribute("error",
                    "Phòng này không còn trống trong khoảng thời gian này!");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + startDate + "&checkOut=" + endDate;
        }

        // 4. KIỂM TRA TRẠNG THÁI BẢO TRÌ
        if (room.getStatus() == Room.RoomStatus.MAINTENANCE) {
            redirectAttributes.addFlashAttribute("error",
                    "Phòng này hiện đang trong quá trình bảo trì, không thể đặt lúc này!");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + startDate + "&checkOut=" + endDate;
        }

        // ĐẢM BẢO ID LÀ NULL ĐỂ TẠO MỚI (Tránh bị Spring bind nhầm ID của Homestay vào
        // ID của Booking)
        booking.setId(null);

        // Tạo booking
        booking.setHomestay(homestay);
        booking.setRoom(room);
        booking.setCustomer(customer);
        booking.setCheckInDate(checkInDate);
        booking.setCheckOutDate(checkOutDate);

        // Tạo mã booking tự động tăng
        String bookingCode = generateBookingCode();
        booking.setBookingCode(bookingCode);
        booking.setStatus(Booking.BookingStatus.PENDING);

        // Tính số đêm và số tiền
        int nightsNum = (int) java.time.temporal.ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        if (nightsNum <= 0)
            nightsNum = 1;
        booking.setNumberOfNights(nightsNum);

        BigDecimal pricePerNight = room.getPrice() != null ? room.getPrice() : BigDecimal.ZERO;

        // Kiểm tra giá phòng
        if (pricePerNight.compareTo(BigDecimal.ZERO) <= 0) {
            redirectAttributes.addFlashAttribute("error", "Giá phòng không hợp lệ! Vui lòng liên hệ quản trị viên.");
            return "redirect:/homestays/" + homestayId + "/book?checkIn=" + startDate + "&checkOut=" + endDate;
        }

        booking.setRoomPrice(pricePerNight);
        BigDecimal totalAmountBeforeDiscount = pricePerNight.multiply(new BigDecimal(nightsNum));

        // Handle Promotion
        BigDecimal discountAmount = BigDecimal.ZERO;
        if (promotionId != null) {
            Optional<Promotion> promoOpt = promotionRepository.findById(promotionId);
            if (promoOpt.isPresent()) {
                Promotion promotion = promoOpt.get();
                booking.setPromotion(promotion);

                if (promotion.getDiscountType() == Promotion.DiscountType.PERCENTAGE) {
                    discountAmount = totalAmountBeforeDiscount.multiply(promotion.getDiscountValue())
                            .divide(new BigDecimal("100"), 0, java.math.RoundingMode.HALF_UP);
                } else {
                    discountAmount = promotion.getDiscountValue();
                }

                // Ensure discount doesn't exceed total
                if (discountAmount.compareTo(totalAmountBeforeDiscount) > 0) {
                    discountAmount = totalAmountBeforeDiscount;
                }
            }
        }

        booking.setDiscountAmount(discountAmount);
        BigDecimal totalAmount = totalAmountBeforeDiscount.subtract(discountAmount);
        booking.setTotalAmount(totalAmount);

        // Lưu booking và lấy đối tượng đã lưu (chứa ID chính xác từ DB)
        Booking savedBooking = bookingRepository.save(booking);

        System.out.println("=== NEW BOOKING CREATED ===");
        System.out.println("Actual Booking ID: " + savedBooking.getId());
        System.out.println("Booking Code: " + savedBooking.getBookingCode());
        System.out.println("==========================");

        return "redirect:/payment/momo?bookingId=" + savedBooking.getId();
    }

    // Phương thức tạo mã booking tự động tăng
    private String generateBookingCode() {
        Optional<Booking> latestBooking = bookingRepository.findTopByOrderByIdDesc();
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

    private LocalDate parseDateSafe(String date) {
        if (date == null || date.isEmpty())
            return null;
        String[] parts = date.split(",");
        for (int i = parts.length - 1; i >= 0; i--) {
            String p = parts[i].trim();
            if (!p.isEmpty()) {
                try {
                    return LocalDate.parse(p);
                } catch (Exception e) {
                    continue;
                }
            }
        }
        return null;
    }

    @GetMapping("/bookings/{id}")
    public String viewBooking(@PathVariable Long id, Model model) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đặt phòng"));

        model.addAttribute("booking", booking);
        model.addAttribute("homestays", homestayRepository.findAll());
        model.addAttribute("customers", customerRepository.findAll());
        model.addAttribute("statuses", Booking.BookingStatus.values());

        // Using update-booking as a detail view
        return "booking/update-booking";
    }

    // ========== TRANG LIÊN HỆ ==========

    @GetMapping("/contact")
    public String contact() {
        return "home/contact";
    }

    @GetMapping("/terms")
    public String terms() {
        return "home/terms";
    }

    @GetMapping("/privacy")
    public String privacy() {
        return "home/privacy";
    }
}
