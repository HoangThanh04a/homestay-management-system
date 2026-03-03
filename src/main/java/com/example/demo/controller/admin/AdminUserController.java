package com.example.demo.controller.admin;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import java.util.List;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // List all users with pagination and search
    @GetMapping
    public String listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) User.Role role,
            @RequestParam(required = false) Boolean active,
            Model model) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        List<User> users = userRepository.findAll();
        
        // Apply filters
        if (search != null && !search.isEmpty()) {
            users = users.stream()
                .filter(u -> u.getUsername().toLowerCase().contains(search.toLowerCase()) ||
                           (u.getEmail() != null && u.getEmail().toLowerCase().contains(search.toLowerCase())))
                .toList();
        }
        
        if (role != null) {
            users = users.stream().filter(u -> u.getRole() == role).toList();
        }
        
        if (active != null) {
            users = users.stream().filter(u -> u.getActive() == active).toList();
        }
        
        model.addAttribute("users", users);
        model.addAttribute("roles", User.Role.values());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", (users.size() + size - 1) / size);
        model.addAttribute("search", search);
        model.addAttribute("selectedRole", role);
        model.addAttribute("selectedActive", active);
        
        return "admin/users/list";
    }

    // Show create user form
    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("user", new User());
        model.addAttribute("roles", User.Role.values());
        return "admin/users/create";
    }

    // Create new user
    @PostMapping("/create")
    public String createUser(@Valid @ModelAttribute User user,
                           BindingResult result,
                           @RequestParam String password,
                           @RequestParam(required = false) String confirmPassword,
                           RedirectAttributes redirectAttributes,
                           Model model) {
        
        // Validation
        if (result.hasErrors()) {
            model.addAttribute("roles", User.Role.values());
            return "admin/users/create";
        }
        
        if (userRepository.findByUsername(user.getUsername()).isPresent()) {
            model.addAttribute("error", "Tên đăng nhập đã tồn tại!");
            model.addAttribute("roles", User.Role.values());
            return "admin/users/create";
        }
        
        if (user.getEmail() != null && userRepository.findByEmail(user.getEmail()).isPresent()) {
            model.addAttribute("error", "Email đã được sử dụng!");
            model.addAttribute("roles", User.Role.values());
            return "admin/users/create";
        }
        
        if (password == null || password.isEmpty()) {
            model.addAttribute("error", "Mật khẩu không được để trống!");
            model.addAttribute("roles", User.Role.values());
            return "admin/users/create";
        }
        
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Mật khẩu xác nhận không khớp!");
            model.addAttribute("roles", User.Role.values());
            return "admin/users/create";
        }
        
        user.setPassword(passwordEncoder.encode(password));
        if (user.getActive() == null) {
            user.setActive(true);
        }
        
        userRepository.save(user);
        redirectAttributes.addFlashAttribute("success", "Tạo người dùng thành công!");
        return "redirect:/admin/users";
    }

    // Show edit user form
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
            return "redirect:/admin/users";
        }
        
        model.addAttribute("user", user);
        model.addAttribute("roles", User.Role.values());
        return "admin/users/edit";
    }

    // Update user
    @PostMapping("/update/{id}")
    public String updateUser(@PathVariable Long id,
                           @Valid @ModelAttribute User user,
                           BindingResult result,
                           @RequestParam(required = false) String newPassword,
                           @RequestParam(required = false) String confirmPassword,
                           RedirectAttributes redirectAttributes,
                           Model model) {
        
        User existingUser = userRepository.findById(id).orElse(null);
        if (existingUser == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
            return "redirect:/admin/users";
        }
        
        if (result.hasErrors()) {
            model.addAttribute("roles", User.Role.values());
            return "admin/users/edit";
        }
        
        // Check username uniqueness (excluding current user)
        userRepository.findByUsername(user.getUsername()).ifPresent(u -> {
            if (!u.getId().equals(id)) {
                model.addAttribute("error", "Tên đăng nhập đã tồn tại!");
                model.addAttribute("roles", User.Role.values());
            }
        });
        
        // Update password if provided
        if (newPassword != null && !newPassword.trim().isEmpty()) {
            if (!newPassword.equals(confirmPassword)) {
                model.addAttribute("error", "Mật khẩu xác nhận không khớp!");
                model.addAttribute("roles", User.Role.values());
                return "admin/users/edit";
            }
            existingUser.setPassword(passwordEncoder.encode(newPassword));
        }
        
        // Update fields
        existingUser.setUsername(user.getUsername());
        existingUser.setEmail(user.getEmail());
        existingUser.setFullName(user.getFullName());
        existingUser.setPhone(user.getPhone());
        existingUser.setRole(user.getRole());
        existingUser.setActive(user.getActive());
        
        userRepository.save(existingUser);
        redirectAttributes.addFlashAttribute("success", "Cập nhật người dùng thành công!");
        return "redirect:/admin/users";
    }

    // Delete user
    @PostMapping("/delete/{id}")
    public String deleteUser(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
            return "redirect:/admin/users";
        }
        
        try {
            userRepository.hardDeleteById(id);
            redirectAttributes.addFlashAttribute("success", "Xóa người dùng vĩnh viễn thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa người dùng! Có thể do người dùng này đang là chủ của homestay hoặc có dữ liệu liên quan khác. Vui lòng vô hiệu hóa tài khoản thay vì xóa.");
        }
        
        return "redirect:/admin/users";
    }

    // Toggle user active status
    @PostMapping("/toggle-active/{id}")
    public String toggleActive(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
            return "redirect:/admin/users";
        }
        
        user.setActive(!user.getActive());
        userRepository.save(user);
        
        String status = user.getActive() ? "kích hoạt" : "vô hiệu hóa";
        redirectAttributes.addFlashAttribute("success", "Đã " + status + " tài khoản thành công!");
        return "redirect:/admin/users";
    }

    // View user details
    @GetMapping("/view/{id}")
    public String viewUser(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
            return "redirect:/admin/users";
        }
        
        model.addAttribute("user", user);
        return "admin/users/view";
    }
}
