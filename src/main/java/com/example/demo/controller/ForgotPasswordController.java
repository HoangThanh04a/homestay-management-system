package com.example.demo.controller;

import com.example.demo.model.PasswordResetToken;
import com.example.demo.model.User;
import com.example.demo.repository.PasswordResetTokenRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Random;

@Controller
public class ForgotPasswordController {

    private static final Logger logger = LoggerFactory.getLogger(ForgotPasswordController.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping("/forgot-password")
    public String showForgotPasswordForm() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    @Transactional
    public String processForgotPassword(@RequestParam String email, RedirectAttributes redirectAttributes) {
        logger.info("Processing forgot password request for email: {}", email);

        Optional<User> userOpt = userRepository.findByEmail(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();

            // Generate 6-digit code
            String code = String.format("%06d", new Random().nextInt(999999));
            logger.info("Generated verification code for user: {}", user.getUsername());

            // Delete old tokens for this user
            tokenRepository.deleteByUsername(user.getUsername());

            // Create new token with 15 minutes expiry
            PasswordResetToken token = new PasswordResetToken(
                    user.getUsername(),
                    code,
                    LocalDateTime.now().plusMinutes(15));
            tokenRepository.save(token);

            // Send email with code
            try {
                String subject = "Mã Xác Thực Đặt Lại Mật Khẩu - Homestay Management";
                String content = String.format(
                        "Xin chào %s,\n\n" +
                                "Bạn đã yêu cầu đặt lại mật khẩu cho tài khoản của mình.\n\n" +
                                "Mã xác thực của bạn là: %s\n\n" +
                                "Mã này có hiệu lực trong 15 phút.\n\n" +
                                "Nếu bạn không yêu cầu đặt lại mật khẩu, vui lòng bỏ qua email này.\n\n" +
                                "Trân trọng,\n" +
                                "Đội ngũ Homestay Management",
                        user.getFullName() != null ? user.getFullName() : user.getUsername(),
                        code);

                emailService.sendMail(email, subject, content);
                logger.info("Verification code sent successfully to email: {}", email);

                redirectAttributes.addFlashAttribute("message", "Mã xác thực đã được gửi đến email của bạn!");
                redirectAttributes.addFlashAttribute("username", user.getUsername());
                redirectAttributes.addFlashAttribute("email", email);
                return "redirect:/verify-code";
            } catch (Exception e) {
                logger.error("Error sending email to: {}", email, e);
                redirectAttributes.addFlashAttribute("error", "Có lỗi khi gửi email. Vui lòng thử lại sau!");
                return "redirect:/forgot-password";
            }
        } else {
            logger.warn("No user found with email: {}", email);
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy tài khoản với email này!");
            return "redirect:/forgot-password";
        }
    }

    @GetMapping("/verify-code")
    public String showVerifyCodeForm(Model model) {
        // Check if username and email are in model (from redirect)
        if (!model.containsAttribute("username")) {
            return "redirect:/forgot-password";
        }
        return "verify-code";
    }

    @PostMapping("/verify-code")
    public String processVerifyCode(
            @RequestParam String username,
            @RequestParam String code,
            RedirectAttributes redirectAttributes) {

        logger.info("Verifying code for username: {}", username);

        Optional<PasswordResetToken> tokenOpt = tokenRepository.findByUsernameAndTokenAndUsedFalse(username, code);

        if (!tokenOpt.isPresent()) {
            logger.warn("Invalid or already used code for username: {}", username);
            redirectAttributes.addFlashAttribute("error", "Mã xác thực không hợp lệ hoặc đã được sử dụng!");
            redirectAttributes.addFlashAttribute("username", username);

            // Get user email to display
            Optional<User> userOpt = userRepository.findByUsername(username);
            if (userOpt.isPresent()) {
                redirectAttributes.addFlashAttribute("email", userOpt.get().getEmail());
            }

            return "redirect:/verify-code";
        }

        PasswordResetToken token = tokenOpt.get();

        if (token.isExpired()) {
            logger.warn("Expired code for username: {}", username);
            redirectAttributes.addFlashAttribute("error", "Mã xác thực đã hết hạn! Vui lòng yêu cầu mã mới.");
            redirectAttributes.addFlashAttribute("username", username);

            // Get user email to display
            Optional<User> userOpt = userRepository.findByUsername(username);
            if (userOpt.isPresent()) {
                redirectAttributes.addFlashAttribute("email", userOpt.get().getEmail());
            }

            return "redirect:/verify-code";
        }

        // Mark token as used
        token.setUsed(true);
        tokenRepository.save(token);

        logger.info("Code verified successfully for username: {}", username);

        // Redirect to reset password page
        redirectAttributes.addFlashAttribute("message", "Mã xác thực hợp lệ! Vui lòng nhập mật khẩu mới.");
        redirectAttributes.addFlashAttribute("username", username);
        return "redirect:/reset-password";
    }

    @GetMapping("/reset-password")
    public String showResetPasswordForm(@RequestParam(required = false) String username, Model model) {
        // Get username from request param or from flash attribute
        if (username != null) {
            model.addAttribute("username", username);
        }

        // If no username, redirect to forgot password
        if (!model.containsAttribute("username") && username == null) {
            return "redirect:/forgot-password";
        }

        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String processResetPassword(
            @RequestParam String username,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes redirectAttributes) {

        logger.info("Processing password reset for username: {}", username);

        Optional<User> userOpt = userRepository.findByUsername(username);

        if (!userOpt.isPresent()) {
            logger.warn("User not found: {}", username);
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy tài khoản!");
            return "redirect:/reset-password";
        }

        if (!newPassword.equals(confirmPassword)) {
            logger.warn("Password mismatch for username: {}", username);
            redirectAttributes.addFlashAttribute("error", "Mật khẩu xác nhận không khớp!");
            redirectAttributes.addFlashAttribute("username", username);
            return "redirect:/reset-password?username=" + username;
        }

        if (newPassword.length() < 6) {
            logger.warn("Password too short for username: {}", username);
            redirectAttributes.addFlashAttribute("error", "Mật khẩu phải có ít nhất 6 ký tự!");
            redirectAttributes.addFlashAttribute("username", username);
            return "redirect:/reset-password?username=" + username;
        }

        User user = userOpt.get();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        logger.info("Password reset successfully for username: {}", username);

        redirectAttributes.addFlashAttribute("message", "Đặt lại mật khẩu thành công! Vui lòng đăng nhập.");
        return "redirect:/login";
    }
}
