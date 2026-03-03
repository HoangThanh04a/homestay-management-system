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

import java.util.List;

@Controller
@RequestMapping({ "/admin/promotions", "/homestay/promotions" })
public class PromotionController {

    @Autowired
    private PromotionRepository promotionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HomestayRepository homestayRepository;

    private String getBaseUrl(User user) {
        return user.getRole() == User.Role.ADMIN ? "/admin/promotions" : "/homestay/promotions";
    }

    @GetMapping
    public String listPromotions(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = userRepository.findByUsername(auth.getName()).orElseThrow();

        // Security check: ensure the URL matches the role
        String currentPath = org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentRequest()
                .build().getPath();
        if (currentPath != null) {
            if (currentUser.getRole() == User.Role.ADMIN && !currentPath.startsWith("/admin")) {
                return "redirect:/admin/promotions";
            }
            if (currentUser.getRole() == User.Role.HOMESTAY && !currentPath.startsWith("/homestay")) {
                return "redirect:/homestay/promotions";
            }
        }

        List<Promotion> promotions;
        if (currentUser.getRole() == User.Role.ADMIN) {
            promotions = promotionRepository.findAll();
        } else {
            promotions = promotionRepository.findByCreatedBy(currentUser);
        }

        model.addAttribute("promotions", promotions);
        model.addAttribute("role", currentUser.getRole().name());
        model.addAttribute("sidebar",
                currentUser.getRole() == User.Role.ADMIN ? "admin/fragments/sidebar" : "host/fragments/sidebar");
        model.addAttribute("baseUrl", getBaseUrl(currentUser));
        return "promotion/list";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = userRepository.findByUsername(auth.getName()).orElseThrow();

        Promotion promotion = new Promotion();
        model.addAttribute("promotion", promotion);
        model.addAttribute("discountTypes", Promotion.DiscountType.values());
        model.addAttribute("role", currentUser.getRole().name());
        model.addAttribute("sidebar",
                currentUser.getRole() == User.Role.ADMIN ? "admin/fragments/sidebar" : "host/fragments/sidebar");
        model.addAttribute("baseUrl", getBaseUrl(currentUser));

        if (currentUser.getRole() == User.Role.HOMESTAY) {
            model.addAttribute("homestays", homestayRepository.findByHost(currentUser));
        } else {
            model.addAttribute("homestays", homestayRepository.findAll());
        }

        return "promotion/create";
    }

    @PostMapping("/create")
    public String createPromotion(@ModelAttribute Promotion promotion,
            @RequestParam(required = false) Long homestayId,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = userRepository.findByUsername(auth.getName()).orElseThrow();

        promotion.setCreatedBy(currentUser);
        if (homestayId != null) {
            promotion.setHomestay(homestayRepository.findById(homestayId).orElse(null));
        }

        promotionRepository.save(promotion);
        redirectAttributes.addFlashAttribute("message", "Khuyến mãi đã được tạo thành công!");
        return "redirect:" + getBaseUrl(currentUser);
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable("id") Long id, Model model, RedirectAttributes redirectAttributes) {
        if (id == null)
            return "redirect:/";
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = userRepository.findByUsername(auth.getName()).orElseThrow();

        Promotion promotion = promotionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khuyến mãi: " + id));

        if (currentUser.getRole() != User.Role.ADMIN) {
            if (!promotion.getCreatedBy().getId().equals(currentUser.getId())) {
                redirectAttributes.addFlashAttribute("error", "Bạn chỉ có thể sửa khuyến mãi của chính mình!");
                return "redirect:" + getBaseUrl(currentUser);
            }
        }

        model.addAttribute("promotion", promotion);
        model.addAttribute("discountTypes", Promotion.DiscountType.values());
        model.addAttribute("role", currentUser.getRole().name());
        model.addAttribute("sidebar",
                currentUser.getRole() == User.Role.ADMIN ? "admin/fragments/sidebar" : "host/fragments/sidebar");
        model.addAttribute("baseUrl", getBaseUrl(currentUser));

        if (currentUser.getRole() == User.Role.HOMESTAY) {
            model.addAttribute("homestays", homestayRepository.findByHost(currentUser));
        } else {
            model.addAttribute("homestays", homestayRepository.findAll());
        }

        return "promotion/edit";
    }

    @PostMapping("/update/{id}")
    public String updatePromotion(@PathVariable("id") Long id, @ModelAttribute Promotion promotionForm,
            @RequestParam(required = false) Long homestayId,
            RedirectAttributes redirectAttributes) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = userRepository.findByUsername(auth.getName()).orElseThrow();

        Promotion existingPromotion = promotionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khuyến mãi"));

        if (currentUser.getRole() != User.Role.ADMIN) {
            if (!existingPromotion.getCreatedBy().getId().equals(currentUser.getId())) {
                return "redirect:" + getBaseUrl(currentUser);
            }
        }

        existingPromotion.setCode(promotionForm.getCode());
        existingPromotion.setName(promotionForm.getName());
        existingPromotion.setDescription(promotionForm.getDescription());
        existingPromotion.setDiscountType(promotionForm.getDiscountType());
        existingPromotion.setDiscountValue(promotionForm.getDiscountValue());
        existingPromotion.setStartDate(promotionForm.getStartDate());
        existingPromotion.setEndDate(promotionForm.getEndDate());

        if (homestayId != null) {
            existingPromotion.setHomestay(homestayRepository.findById(homestayId).orElse(null));
        } else {
            existingPromotion.setHomestay(null);
        }

        promotionRepository.save(existingPromotion);
        redirectAttributes.addFlashAttribute("message", "Cập nhật khuyến mãi thành công!");
        return "redirect:" + getBaseUrl(currentUser);
    }

    @PostMapping("/delete/{id}")
    public String deletePromotion(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        if (id == null)
            return "redirect:/";
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = userRepository.findByUsername(auth.getName()).orElseThrow();

        Promotion promotion = promotionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khuyến mãi"));

        if (currentUser.getRole() != User.Role.ADMIN) {
            if (!promotion.getCreatedBy().getId().equals(currentUser.getId())) {
                redirectAttributes.addFlashAttribute("error", "Bạn chỉ có thể xoá khuyến mãi của chính mình!");
                return "redirect:" + getBaseUrl(currentUser);
            }
        }

        if (promotion != null) {
            promotionRepository.delete(promotion);
        }
        redirectAttributes.addFlashAttribute("message", "Xoá khuyến mãi thành công!");
        return "redirect:" + getBaseUrl(currentUser);
    }
}
