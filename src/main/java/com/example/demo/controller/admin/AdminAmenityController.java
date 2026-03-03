package com.example.demo.controller.admin;

import com.example.demo.model.Amenity;
import com.example.demo.service.AmenityService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
@RequestMapping("/admin/amenities")
public class AdminAmenityController {

    @Autowired
    private AmenityService amenityService;

    // Xem danh sách
    @GetMapping
    public String listAmenities(Model model) {
        model.addAttribute("amenities", amenityService.getAllAmenities());
        return "admin/amenities/index";
    }

    // Form thêm mới
    @GetMapping("/create")
    public String showCreateForm(Model model) {
        if (!model.containsAttribute("amenity")) {
            model.addAttribute("amenity", new Amenity());
        }
        return "admin/amenities/create";
    }

    // Xử lý thêm mới
    @PostMapping("/create")
    public String addAmenity(@Valid @ModelAttribute("amenity") Amenity amenity, 
                             BindingResult result, 
                             RedirectAttributes redirectAttributes,
                             Model model) {
        
        if (amenityService.existsByName(amenity.getName())) {
            result.rejectValue("name", "error.amenity", "Tên tiện ích đã tồn tại");
        }

        if (result.hasErrors()) {
            return "admin/amenities/create";
        }

        amenityService.saveAmenity(amenity);
        redirectAttributes.addFlashAttribute("success", "Thêm tiện ích thành công!");
        return "redirect:/admin/amenities";
    }

    // Form chỉnh sửa
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        Optional<Amenity> amenity = amenityService.getAmenityById(id);
        if (amenity.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy tiện ích!");
            return "redirect:/admin/amenities";
        }
        model.addAttribute("amenity", amenity.get());
        return "admin/amenities/edit";
    }

    // Xử lý cập nhật
    @PostMapping("/update/{id}")
    public String updateAmenity(@PathVariable Long id,
                                @Valid @ModelAttribute("amenity") Amenity amenity,
                                BindingResult result,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        if (result.hasErrors()) {
             return "admin/amenities/edit";
        }
        
        amenity.setId(id);
        amenityService.saveAmenity(amenity);
        redirectAttributes.addFlashAttribute("success", "Cập nhật tiện ích thành công!");
        return "redirect:/admin/amenities";
    }

    // Xóa
    @PostMapping("/delete/{id}")
    public String deleteAmenity(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        try {
            amenityService.deleteAmenity(id);
            redirectAttributes.addFlashAttribute("success", "Xóa tiện ích thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa tiện ích này!");
        }
        return "redirect:/admin/amenities";
    }
}
