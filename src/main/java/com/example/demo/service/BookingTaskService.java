package com.example.demo.service;

import com.example.demo.model.Booking;
import com.example.demo.model.Room;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.RoomRepository;
import com.example.demo.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class BookingTaskService {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private EmailService emailService;

    /**
     * Tự động quét và giải phóng phòng khi tới ngày check-out.
     */
    @Scheduled(cron = "0 0 * * * *") // Chạy vào đầu mỗi giờ
    @Transactional
    public void autoReleaseRooms() {
        LocalDate today = LocalDate.now();

        // 1. Giải phóng phòng cho các đơn đã xong
        System.out.println("--- BẮT ĐẦU QUÉT TỰ ĐỘNG GIẢI PHÓNG PHÒNG (" + today + ") ---");
        List<Booking> expiredBookings = bookingRepository.findAll().stream()
                .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED
                        || b.getStatus() == Booking.BookingStatus.CHECKED_IN)
                .filter(b -> b.getCheckOutDate().isBefore(today) || b.getCheckOutDate().isEqual(today))
                .filter(b -> b.getRoom() != null)
                .toList();

        for (Booking booking : expiredBookings) {
            System.out.println("Tự động hoàn thành đặt phòng: " + booking.getBookingCode());
            if (booking.getRoom() != null) {
                Room room = booking.getRoom();
                room.setStatus(Room.RoomStatus.AVAILABLE);
                roomRepository.save(room);
            }
            booking.setStatus(Booking.BookingStatus.COMPLETED);
            if (booking.getCheckOutTime() == null) {
                booking.setCheckOutTime(java.time.LocalDateTime.now());
            }
            bookingRepository.save(booking);
        }

        // 2. Tự động hủy đơn No-show (Nếu quá ngày check-in mà chưa check-in)
        autoCancelNoShowBookings(today);

        System.out.println("--- KẾT THÚC QUÉT TỰ ĐỘNG ---");
    }

    @Transactional
    public void autoCancelNoShowBookings(LocalDate today) {
        System.out.println("--- BẮT ĐẦU QUÉT TỰ ĐỘNG HỦY ĐƠN NO-SHOW ---");
        List<Booking> noShowBookings = bookingRepository.findAll().stream()
                .filter(b -> b.getStatus() == Booking.BookingStatus.CONFIRMED)
                .filter(b -> b.getCheckInDate().isBefore(today))
                .toList();

        for (Booking booking : noShowBookings) {
            System.out.println("Tự động hủy đơn no-show: " + booking.getBookingCode());

            booking.setStatus(Booking.BookingStatus.CANCELLED);
            booking.setCancellationReason("Hệ thống tự động hủy do khách không check-in đúng ngày.");
            booking.setCancelledAt(java.time.LocalDateTime.now());

            // Hoàn tiền 50% nếu đã thanh toán
            if (booking.isPaid()) {
                BigDecimal refundAmount = booking.getTotalAmount().multiply(new BigDecimal("0.5"));
                com.example.demo.model.Payment refund = new com.example.demo.model.Payment();
                refund.setBooking(booking);
                refund.setAmount(refundAmount);
                refund.setStatus(com.example.demo.model.Payment.PaymentStatus.REFUNDED);
                refund.setMethod(com.example.demo.model.Payment.PaymentMethod.BANK_TRANSFER);
                refund.setNotes("Hoàn tiền 50% do đơn bị hủy tự động (No-show)");
                paymentRepository.save(refund);
            }

            if (booking.getRoom() != null) {
                Room room = booking.getRoom();
                room.setStatus(Room.RoomStatus.AVAILABLE);
                roomRepository.save(room);
            }

            bookingRepository.save(booking);
            sendNoShowCancellationEmail(booking);
        }
    }

    private void sendNoShowCancellationEmail(Booking booking) {
        try {
            String subject = "🔔 Thông báo hủy đơn đặt phòng tự động - " + booking.getBookingCode();
            String customerEmail = booking.getCustomer().getEmail();

            BigDecimal refundAmount = booking.getTotalAmount().multiply(new BigDecimal("0.5"));
            String refundStr = java.text.NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"))
                    .format(refundAmount);

            String html = "<html><body>" +
                    "<h2>Thông báo hủy đơn đặt phòng</h2>" +
                    "<p>Chào " + booking.getCustomer().getFullName() + ",</p>" +
                    "<p>Đơn đặt phòng <b>" + booking.getBookingCode() + "</b> tại <b>" + booking.getHomestay().getName()
                    + "</b> đã bị hệ thống tự động hủy.</p>" +
                    "<p><b>Lý do:</b> Bạn đã quá hạn check-in (ngày " + booking.getCheckInDate()
                    + ") mà không thực hiện nhận phòng.</p>" +
                    "<p>Theo chính sách của chúng tôi, bạn được <b>hoàn lại 50%</b> tổng giá trị đơn hàng.</p>" +
                    "<p><b>Số tiền hoàn lại:</b> <span style='color: red;'>" + refundStr + "</span></p>" +
                    "<p>Số tiền này sẽ được chuyển về phương thức thanh toán của bạn trong vòng 3-5 ngày làm việc.</p>"
                    +
                    "<p>Trân trọng,<br/>Đội ngũ TripAI</p>" +
                    "</body></html>";

            emailService.sendHtmlMail(customerEmail, subject, html);
        } catch (Exception e) {
            System.err.println("Lỗi gửi email hủy đơn no-show: " + e.getMessage());
        }
    }
}
