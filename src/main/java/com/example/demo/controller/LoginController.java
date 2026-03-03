package com.example.demo.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    private static final Logger logger = LoggerFactory.getLogger(LoginController.class);

    @GetMapping("/login")
    public String loginPage(Model model,
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String logout,
            @RequestParam(required = false) String locked) {
        // Log server-side to console client-side
        model.addAttribute("consoleLog", "SERVER LOG: Truy cập trang đăng nhập");

        if (error != null) {
            if (locked != null) {
                logger.warn("Đăng nhập thất bại - Tài khoản đã bị khóa");
                model.addAttribute("error", "Tài khoản của bạn đã bị vô hiệu hóa! Vui lòng liên hệ quản trị viên.");
            } else {
                logger.warn("Đăng nhập thất bại - Tên đăng nhập hoặc mật khẩu không đúng");
                model.addAttribute("error", "Tên đăng nhập hoặc mật khẩu không đúng!");
            }
            model.addAttribute("consoleError", "SERVER LOG: Đăng nhập thất bại");
        }
        if (logout != null) {
            logger.info("Người dùng đã đăng xuất thành công");
            model.addAttribute("message", "Bạn đã đăng xuất thành công!");
            model.addAttribute("consoleLog", "SERVER LOG: Người dùng đã đăng xuất thành công");
        }
        return "login";
    }
}
