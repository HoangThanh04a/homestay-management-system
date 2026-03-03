package com.example.demo.service;

import com.example.demo.dto.PaymentCallbackDTO;
import com.example.demo.model.Booking;
import com.example.demo.model.Payment;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.RoomRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RoomRepository roomRepository;
    private final EmailService emailService;

    public PaymentService(BookingRepository bookingRepository, PaymentRepository paymentRepository,
            RoomRepository roomRepository, EmailService emailService) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.roomRepository = roomRepository;
        this.emailService = emailService;
    }

    // MoMo settings
    @Value("${momo.api-endpoint:https://test-payment.momo.vn/v2/gateway/api/create}")
    private String MOMO_ENDPOINT;
    @Value("${momo.partner-code:MOMO}")
    private String MOMO_PARTNER_CODE;
    @Value("${momo.access-key:F8BBA842ECF85}")
    private String MOMO_ACCESS_KEY;
    @Value("${momo.secret-key:K951B6PE1waDMi640xX08PD3vg6EkVlz}")
    private String MOMO_SECRET_KEY;
    @Value("${momo.return-url:http://localhost:8082/payment/momo/callback}")
    private String MOMO_REDIRECT_URL;
    @Value("${momo.notify-url:http://localhost:8082/payment/momo/ipn}")
    private String MOMO_IPN_URL;

    // VNPay settings
    private static final String VNP_TMN_CODE = "NJJ0R8FS";
    private static final String VNP_HASH_SECRET = "BYKJBHPPZKQMKBIBGGXIYKWYFAYSJXCW";
    private static final String VNP_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
    private static final String VNP_RETURN_URL = "http://localhost:8082/payment/vnpay/callback";

    // PayPal settings
    private static final String PAYPAL_CLIENT_ID = "AevGivGmTZfIegwxaBloFbBkZL28EuV2CKbXlfA3uln3Eu6IFweg1EP1X6-GJx93l8UWGkfuQQIEMuA2";
    private static final String PAYPAL_CLIENT_SECRET = "EG6HcSTrsDRzospsGxYQdB-JCXzE4GWVTgvcDE_Zm7l1iby7p-3FlO3dZv-1tCBLkwP8S7anfXnuuDjy";
    private static final String PAYPAL_ENDPOINT = "https://api-m.sandbox.paypal.com";
    private static final String PAYPAL_RETURN_URL = "http://localhost:8082/payment/paypal/callback";
    private static final double VND_TO_USD_RATE = 25000.0;

    // --- MoMo logic ---

    public String createMoMoPaymentUrl(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng"));

        BigDecimal amount = booking.getTotalAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền thanh toán không hợp lệ");
        }

        long amountLong = amount.longValue();
        String orderId = booking.getBookingCode() + "_" + System.currentTimeMillis();
        String requestId = String.valueOf(System.currentTimeMillis());
        String orderInfo = "Thanh toán đơn đặt phòng #" + booking.getBookingCode();

        String extraData = Base64.getEncoder()
                .encodeToString(String.valueOf(booking.getId()).getBytes(StandardCharsets.UTF_8));

        String rawHash = "accessKey=" + MOMO_ACCESS_KEY +
                "&amount=" + amountLong +
                "&extraData=" + extraData +
                "&ipnUrl=" + MOMO_IPN_URL +
                "&orderId=" + orderId +
                "&orderInfo=" + orderInfo +
                "&partnerCode=" + MOMO_PARTNER_CODE +
                "&redirectUrl=" + MOMO_REDIRECT_URL +
                "&requestId=" + requestId +
                "&requestType=captureWallet";
        String signature = hmacSHA256(MOMO_SECRET_KEY, rawHash);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("partnerCode", MOMO_PARTNER_CODE);
        data.put("accessKey", MOMO_ACCESS_KEY);
        data.put("requestId", requestId);
        data.put("amount", String.valueOf(amountLong));
        data.put("orderId", orderId);
        data.put("orderInfo", orderInfo);
        data.put("redirectUrl", MOMO_REDIRECT_URL);
        data.put("ipnUrl", MOMO_IPN_URL);
        data.put("extraData", extraData);
        data.put("requestType", "captureWallet");
        data.put("lang", "vi");
        data.put("signature", signature);

        try {
            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(data);

            HttpURLConnection conn = (HttpURLConnection) URI.create(MOMO_ENDPOINT).toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }

            int status = conn.getResponseCode();
            InputStream is = (status >= 400) ? conn.getErrorStream() : conn.getInputStream();
            String response = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines()
                    .collect(Collectors.joining());

            log.info("MoMo response: {}", response);

            if (status != 200)
                throw new RuntimeException("MoMo HTTP error: " + status);

            @SuppressWarnings("unchecked")
            Map<String, Object> resp = mapper.readValue(response, Map.class);
            if ("0".equals(String.valueOf(resp.get("resultCode"))))
                return (String) resp.get("payUrl");
            throw new RuntimeException("MoMo error: " + resp.get("message"));
        } catch (Exception e) {
            log.error("MoMo payment error", e);
            throw new RuntimeException("Failed to create MoMo payment", e);
        }
    }

    @Transactional
    public PaymentCallbackDTO processMoMoCallback(Map<String, String> momoData) {
        String resultCode = momoData.getOrDefault("resultCode", momoData.get("errorCode"));
        String amountStr = momoData.get("amount");
        String extraData = momoData.get("extraData");
        String transId = momoData.get("transId");

        boolean isSuccess = "0".equals(resultCode);
        Booking booking = null;
        if (extraData != null) {
            try {
                String decodedExtraData = new String(Base64.getDecoder().decode(extraData), StandardCharsets.UTF_8);
                booking = bookingRepository.findById(Long.parseLong(decodedExtraData)).orElse(null);
            } catch (Exception e) {
                log.error("Error parsing MoMo extraData", e);
            }
        }

        if (isSuccess && booking != null) {
            completeBookingPayment(booking, new BigDecimal(amountStr), Payment.PaymentMethod.MOMO, transId);
            return PaymentCallbackDTO.builder().success(true).booking(booking).amount(new BigDecimal(amountStr))
                    .message("Thành công").build();
        }
        return PaymentCallbackDTO.builder().success(false).booking(booking).message("Thất bại").build();
    }

    // --- VNPay logic ---

    public String createVNPayPaymentUrl(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(() -> new RuntimeException("Not found"));
        BigDecimal amount = booking.getTotalAmount() != null ? booking.getTotalAmount() : BigDecimal.ZERO;
        String vnp_Amount = amount.multiply(BigDecimal.valueOf(100)).toBigInteger().toString();
        String vnp_TxnRef = booking.getBookingCode() + "_" + System.currentTimeMillis();
        String vnp_CreateDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));

        Map<String, String> vnp_Params = new TreeMap<>();
        vnp_Params.put("vnp_Version", "2.1.0");
        vnp_Params.put("vnp_Command", "pay");
        vnp_Params.put("vnp_TmnCode", VNP_TMN_CODE);
        vnp_Params.put("vnp_Amount", vnp_Amount);
        vnp_Params.put("vnp_CurrCode", "VND");
        vnp_Params.put("vnp_TxnRef", vnp_TxnRef);
        vnp_Params.put("vnp_OrderInfo", "PaymentOrder_" + booking.getBookingCode());
        vnp_Params.put("vnp_OrderType", "other");
        vnp_Params.put("vnp_Locale", "vn");
        vnp_Params.put("vnp_ReturnUrl", VNP_RETURN_URL);
        vnp_Params.put("vnp_IpAddr", "127.0.0.1");
        vnp_Params.put("vnp_CreateDate", vnp_CreateDate);

        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : vnp_Params.entrySet()) {
            if (entry.getValue() != null && !entry.getValue().isEmpty()) {
                hashData.append(entry.getKey()).append('=')
                        .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
                query.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)).append('=')
                        .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
                hashData.append('&');
                query.append('&');
            }
        }
        if (hashData.length() > 0)
            hashData.setLength(hashData.length() - 1);
        if (query.length() > 0)
            query.setLength(query.length() - 1);

        String vnp_SecureHash = hmacSHA512(VNP_HASH_SECRET, hashData.toString());
        return VNP_URL + "?" + query.toString() + "&vnp_SecureHash=" + vnp_SecureHash;
    }

    @Transactional
    public PaymentCallbackDTO processVNPayCallback(Map<String, String> vnpayData) {
        String vnp_ResponseCode = vnpayData.get("vnp_ResponseCode");
        String vnp_TxnRef = vnpayData.get("vnp_TxnRef");
        String vnp_Amount = vnpayData.get("vnp_Amount");
        boolean isSuccess = "00".equals(vnp_ResponseCode);
        Booking booking = null;
        BigDecimal amount = null;
        if (vnp_TxnRef != null) {
            String bookingCode = vnp_TxnRef.split("_")[0];
            booking = bookingRepository.findByBookingCode(bookingCode).orElse(null);
            if (vnp_Amount != null)
                amount = new BigDecimal(vnp_Amount).divide(BigDecimal.valueOf(100));
        }
        if (isSuccess && booking != null) {
            completeBookingPayment(booking, amount, Payment.PaymentMethod.BANK_TRANSFER,
                    vnpayData.get("vnp_TransactionNo"));
            return PaymentCallbackDTO.builder().success(true).booking(booking).amount(amount).message("Thành công")
                    .build();
        }
        return PaymentCallbackDTO.builder().success(false).booking(booking).message("Thất bại").build();
    }

    // --- PayPal logic ---

    public String createPayPalPaymentUrl(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(() -> new RuntimeException("Not found"));
        try {
            String accessToken = getPayPalAccessToken();
            String usdAmount = String.format("%.2f", booking.getTotalAmount().doubleValue() / VND_TO_USD_RATE);
            Map<String, Object> orderData = new LinkedHashMap<>();
            orderData.put("intent", "CAPTURE");
            Map<String, Object> purchaseUnit = new HashMap<>();
            Map<String, Object> amountMap = new HashMap<>();
            amountMap.put("currency_code", "USD");
            amountMap.put("value", usdAmount);
            purchaseUnit.put("amount", amountMap);
            orderData.put("purchase_units", List.of(purchaseUnit));
            Map<String, Object> context = new HashMap<>();
            context.put("return_url", PAYPAL_RETURN_URL + "?bookingId=" + booking.getId());
            context.put("cancel_url", "http://localhost:8082/");
            orderData.put("application_context", context);
            String json = new ObjectMapper().writeValueAsString(orderData);
            HttpURLConnection conn = (HttpURLConnection) URI.create(PAYPAL_ENDPOINT + "/v2/checkout/orders").toURL()
                    .openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + accessToken);
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }
            String response = new BufferedReader(new InputStreamReader(conn.getInputStream())).lines()
                    .collect(Collectors.joining());
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = new ObjectMapper().readValue(response, Map.class);
            @SuppressWarnings("unchecked")
            List<Map<String, String>> links = (List<Map<String, String>>) resp.get("links");
            for (Map<String, String> link : links) {
                if ("approve".equals(link.get("rel")))
                    return link.get("href");
            }
        } catch (Exception e) {
            log.error("PayPal error", e);
        }
        throw new RuntimeException("Failed to create PayPal payment");
    }

    @Transactional
    public PaymentCallbackDTO processPayPalCallback(Map<String, String> paypalData) {
        String token = paypalData.get("token");
        String bookingIdStr = paypalData.get("bookingId");
        if (token == null || bookingIdStr == null)
            return PaymentCallbackDTO.builder().success(false).message("Missing info").build();
        try {
            Booking booking = bookingRepository.findById(Long.parseLong(bookingIdStr)).orElse(null);
            if (booking != null) {
                String accessToken = getPayPalAccessToken();
                HttpURLConnection conn = (HttpURLConnection) URI
                        .create(PAYPAL_ENDPOINT + "/v2/checkout/orders/" + token + "/capture").toURL().openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Authorization", "Bearer " + accessToken);
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write("{}".getBytes());
                }
                String response = new BufferedReader(new InputStreamReader(conn.getInputStream())).lines()
                        .collect(Collectors.joining());
                @SuppressWarnings("unchecked")
                Map<String, Object> resp = new ObjectMapper().readValue(response, Map.class);
                if ("COMPLETED".equals(resp.get("status"))) {
                    completeBookingPayment(booking, booking.getTotalAmount(), Payment.PaymentMethod.BANK_TRANSFER,
                            (String) resp.get("id"));
                    return PaymentCallbackDTO.builder().success(true).booking(booking).amount(booking.getTotalAmount())
                            .message("Thành công").build();
                }
            }
        } catch (Exception e) {
            log.error("PayPal capture error", e);
        }
        return PaymentCallbackDTO.builder().success(false).message("Failed").build();
    }

    private String getPayPalAccessToken() throws Exception {
        String auth = PAYPAL_CLIENT_ID + ":" + PAYPAL_CLIENT_SECRET;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
        HttpURLConnection conn = (HttpURLConnection) URI.create(PAYPAL_ENDPOINT + "/v1/oauth2/token").toURL()
                .openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Authorization", "Basic " + encodedAuth);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write("grant_type=client_credentials".getBytes());
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> resp = new ObjectMapper().readValue(conn.getInputStream(), Map.class);
        return (String) resp.get("access_token");
    }

    private void completeBookingPayment(Booking booking, BigDecimal amount, Payment.PaymentMethod method,
            String transId) {
        if (booking.getStatus() != Booking.BookingStatus.CONFIRMED) {
            booking.setStatus(Booking.BookingStatus.CONFIRMED);
            bookingRepository.save(booking);
            if (booking.getRoom() != null) {
                booking.getRoom().setStatus(com.example.demo.model.Room.RoomStatus.BOOKED);
                roomRepository.save(booking.getRoom());
            }
            Payment p = new Payment();
            p.setBooking(booking);
            p.setAmount(amount != null ? amount : booking.getTotalAmount());
            p.setMethod(method);
            p.setStatus(Payment.PaymentStatus.COMPLETED);
            p.setTransactionId(transId);
            paymentRepository.save(p);
            sendInvoiceEmail(booking, transId);
        }
    }

    private void sendInvoiceEmail(Booking booking, String transId) {
        try {
            String subject = "✅ Thanh toán thành công - " + booking.getBookingCode() + " | TripAI";

            String homestayName = booking.getHomestay() != null ? booking.getHomestay().getName() : "TripAI Homestay";
            String roomName = booking.getRoom() != null ? booking.getRoom().getName() : "Phòng nghỉ";
            String customerName = booking.getCustomer() != null ? booking.getCustomer().getFullName() : "Quý khách";

            java.time.format.DateTimeFormatter dateFormatter = java.time.format.DateTimeFormatter
                    .ofPattern("dd/MM/yyyy");
            String checkIn = booking.getCheckInDate() != null ? booking.getCheckInDate().format(dateFormatter) : "-";
            String checkOut = booking.getCheckOutDate() != null ? booking.getCheckOutDate().format(dateFormatter) : "-";

            java.text.NumberFormat nf = java.text.NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"));
            String totalStr = nf.format(booking.getTotalAmount() != null ? booking.getTotalAmount() : BigDecimal.ZERO);
            String roomPriceStr = nf.format(booking.getRoomPrice() != null ? booking.getRoomPrice() : BigDecimal.ZERO);
            String discountStr = nf
                    .format(booking.getDiscountAmount() != null ? booking.getDiscountAmount() : BigDecimal.ZERO);

            String html = "<!DOCTYPE html><html>" +
                    "<head><style>" +
                    "body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; line-height: 1.6; color: #333; margin: 0; padding: 0; }"
                    +
                    ".container { max-width: 600px; margin: 20px auto; border: 1px solid #eee; border-radius: 10px; overflow: hidden; box-shadow: 0 4px 10px rgba(0,0,0,0.05); }"
                    +
                    ".header { background: linear-gradient(135deg, #198754 0%, #157347 100%); color: white; padding: 30px; text-align: center; }"
                    +
                    ".content { padding: 30px; }" +
                    ".invoice-box { background: #f9f9f9; padding: 20px; border-radius: 8px; margin-bottom: 20px; }" +
                    ".row { display: flex; justify-content: space-between; margin-bottom: 10px; }" +
                    ".label { color: #666; font-size: 0.9em; }" +
                    ".footer { background: #f1f1f1; padding: 20px; text-align: center; font-size: 0.8em; color: #888; border-top: 1px solid #eee; }"
                    +
                    "table { width: 100%; border-collapse: collapse; margin: 20px 0; }" +
                    "th { text-align: left; border-bottom: 2px solid #eee; padding: 10px; color: #666; }" +
                    "td { padding: 10px; border-bottom: 1px solid #eee; }" +
                    ".total { font-size: 1.2em; font-weight: bold; color: #198754; }" +
                    ".badge { display: inline-block; padding: 5px 12px; border-radius: 50px; background: #d1e7dd; color: #0f5132; font-weight: bold; font-size: 0.8em; }"
                    +
                    "</style></head><body>" +
                    "<div class='container'>" +
                    "  <div class='header'>" +
                    "    <div style='font-size: 40px; margin-bottom: 10px;'>✅</div>" +
                    "    <h2 style='margin: 0;'>THANH TOÁN THÀNH CÔNG</h2>" +
                    "    <p style='margin: 5px 0 0 0; opacity: 0.9;'>Cảm ơn bạn đã lựa chọn TripAI</p>" +
                    "  </div>" +
                    "  <div class='content'>" +
                    "    <p>Chào <strong>" + customerName + "</strong>,</p>" +
                    "    <p>Giao dịch của bạn đã được hệ thống xác nhận thành công. Dưới đây là thông tin hoá đơn điện tử cho đặt phòng của bạn:</p>"
                    +
                    "    " +
                    "    <div class='invoice-box'>" +
                    "      <div style='display: flex; justify-content: space-between; align-items: center; border-bottom: 1px dashed #ccc; padding-bottom: 10px; margin-bottom: 15px;'>"
                    +
                    "        <span style='font-weight: bold;'>Mã đặt phòng: <span style='color: #198754;'>"
                    + booking.getBookingCode() + "</span></span>" +
                    "        <span class='badge'>ĐÃ QUYẾT TOÁN</span>" +
                    "      </div>" +
                    "      <p style='margin: 5px 0;'><strong>" + homestayName + "</strong></p>" +
                    "      <p style='margin: 5px 0; color: #666; font-size: 0.9em;'><i class='bi bi-door-open'></i> "
                    + roomName + "</p>" +
                    "      <div style='margin-top: 15px; display: table; width: 100%; border-top: 1px solid #eee; padding-top: 10px;'>"
                    +
                    "        <div style='display: table-cell;'> <small style='color:#888'>Nhận phòng</small><br><strong>"
                    + checkIn + "</strong> </div>" +
                    "        <div style='display: table-cell; text-align: right;'> <small style='color:#888'>Trả phòng</small><br><strong>"
                    + checkOut + "</strong> </div>" +
                    "      </div>" +
                    "    </div>" +
                    "    " +
                    "    <h3>Chi tiết thanh toán</h3>" +
                    "    <table>" +
                    "      <thead><tr><th>Mục</th><th style='text-align: right;'>Thành tiền</th></tr></thead>" +
                    "      <tbody>" +
                    "        <tr>" +
                    "          <td>Tiền phòng (" + booking.getNumberOfNights() + " đêm x " + roomPriceStr + ")</td>" +
                    "          <td style='text-align: right;'>"
                    + nf.format(booking.getRoomPrice().multiply(BigDecimal.valueOf(booking.getNumberOfNights())))
                    + "</td>" +
                    "        </tr>" +
                    "        <tr style='color: #dc3545;'>" +
                    "          <td>Giảm giá</td>" +
                    "          <td style='text-align: right;'>- " + discountStr + "</td>" +
                    "        </tr>" +
                    "        <tr class='total'>" +
                    "          <td>TỔNG CỘNG</td>" +
                    "          <td style='text-align: right;'>" + totalStr + "</td>" +
                    "        </tr>" +
                    "      </tbody>" +
                    "    </table>" +
                    "    " +
                    "    <div style='margin-top: 20px; font-size: 0.9em; border-left: 4px solid #198754; padding-left: 15px;'>"
                    +
                    "      <p style='margin: 0;'><strong>Mã giao dịch:</strong> " + transId + "</p>" +
                    "      <p style='margin: 0;'><strong>Thời gian:</strong> "
                    + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy"))
                    + "</p>" +
                    "    </div>" +
                    "  </div>" +
                    "  <div class='footer'>" +
                    "    <p style='margin: 0 0 10px 0;'>TripAI - Nâng tầm trải nghiệm du lịch của bạn</p>" +
                    "    <p style='margin: 0;'>Hotline: 1900 6789 | Email: support@tripai.vn</p>" +
                    "    <p style='margin: 10px 0 0 0;'>&copy; 2025 TripAI. All rights reserved.</p>" +
                    "  </div>" +
                    "</div>" +
                    "</body></html>";

            emailService.sendHtmlMail(booking.getCustomer().getEmail(), subject, html);
        } catch (Exception e) {
            log.error("Cấu trúc mail hoá đơn gặp lỗi", e);
        }
    }

    private String hmacSHA256(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String hmacSHA512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
