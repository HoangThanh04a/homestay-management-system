package com.example.demo.controller;

import com.example.demo.dto.PaymentCallbackDTO;
import com.example.demo.service.PaymentService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Controller
@RequestMapping("/payment")
public class PaymentViewController {
    private static final Logger log = LoggerFactory.getLogger(PaymentViewController.class);
    private final PaymentService paymentService;

    public PaymentViewController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // --- Initiation endpoints ---

    @GetMapping("/momo")
    public String payMomo(@RequestParam Long bookingId) {
        String payUrl = paymentService.createMoMoPaymentUrl(bookingId);
        return "redirect:" + payUrl;
    }

    @GetMapping("/vnpay")
    public String payVNPay(@RequestParam Long bookingId) {
        String payUrl = paymentService.createVNPayPaymentUrl(bookingId);
        return "redirect:" + payUrl;
    }

    @GetMapping("/paypal")
    public String payPayPal(@RequestParam Long bookingId) {
        String payUrl = paymentService.createPayPalPaymentUrl(bookingId);
        return "redirect:" + payUrl;
    }

    // --- Callback endpoints (As requested) ---

    @GetMapping("/vnpay/callback")
    public String vnpayCallback(@RequestParam Map<String, String> params, Model model) {
        log.info("VNPay callback received with params: {}", params);
        try {
            PaymentCallbackDTO callback = paymentService.processVNPayCallback(params);
            model.addAttribute("success", callback.isSuccess());
            model.addAttribute("booking", callback.getBooking());
            model.addAttribute("amount", callback.getAmount());
            model.addAttribute("message", callback.getMessage());
            model.addAttribute("status", callback.isSuccess() ? "success" : "failed");
        } catch (Exception e) {
            log.error("Error processing VNPay callback", e);
            model.addAttribute("success", false);
            model.addAttribute("status", "failed");
            model.addAttribute("message", "Cập nhật database thất bại: " + e.getMessage());
        }
        return "payment/callback"; // Using callback.html as requested
    }

    @GetMapping("/momo/callback")
    public String momoCallback(@RequestParam Map<String, String> params, Model model) {
        log.info("MoMo callback received with params: {}", params);
        try {
            Map<String, String> momoData = new HashMap<>(params);
            if (params.containsKey("resultCode")) {
                momoData.put("errorCode", params.get("resultCode"));
            }
            PaymentCallbackDTO callback = paymentService.processMoMoCallback(momoData);

            model.addAttribute("success", callback.isSuccess());
            model.addAttribute("booking", callback.getBooking());
            model.addAttribute("amount", callback.getAmount());
            model.addAttribute("message", callback.getMessage());
            model.addAttribute("status", callback.isSuccess() ? "success" : "failed");
        } catch (Exception e) {
            log.error("Error processing MoMo callback", e);
            model.addAttribute("success", false);
            model.addAttribute("status", "failed");
            model.addAttribute("message", "Lỗi xử lý callback: " + e.getMessage());
        }
        return "payment/callback";
    }

    @GetMapping("/paypal/callback")
    public String paypalCallback(@RequestParam Map<String, String> params, Model model) {
        log.info("PayPal callback received with params: {}", params);
        try {
            PaymentCallbackDTO callback = paymentService.processPayPalCallback(params);
            model.addAttribute("success", callback.isSuccess());
            model.addAttribute("booking", callback.getBooking());
            model.addAttribute("amount", callback.getAmount());
            model.addAttribute("message", callback.getMessage());
            model.addAttribute("status", callback.isSuccess() ? "success" : "failed");
        } catch (Exception e) {
            log.error("Error processing PayPal callback", e);
            model.addAttribute("success", false);
            model.addAttribute("status", "failed");
            model.addAttribute("message", "Lỗi xử lý callback PayPal: " + e.getMessage());
        }
        return "payment/callback";
    }

    // Support for the old redirect URL in application.properties if needed
    @GetMapping("/momo-return")
    public String momoReturn(@RequestParam Map<String, String> params, Model model) {
        return momoCallback(params, model);
    }
}
