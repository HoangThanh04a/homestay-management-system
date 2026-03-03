package com.example.demo.controller.admin;

import com.example.demo.model.RoomType;
import com.example.demo.repository.RoomTypeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin/room-types")
public class AdminRoomTypeController {

    @Autowired
    private RoomTypeRepository roomTypeRepository;

    private static final String[] ROOM_TYPE_COLORS = {
            "#6366f1", "#10b981", "#f59e0b", "#ef4444", "#8b5cf6",
            "#ec4899", "#06b6d4", "#f97316", "#14b8a6", "#3b82f6"
    };

    @GetMapping
    public String index(Model model) {
        List<RoomType> types = roomTypeRepository.findAll();
        boolean updated = false;
        for (RoomType rt : types) {
            if (rt.getColorCode() == null) {
                rt.setColorCode(ROOM_TYPE_COLORS[new java.util.Random().nextInt(ROOM_TYPE_COLORS.length)]);
                roomTypeRepository.save(rt);
                updated = true;
            }
        }
        if (updated)
            types = roomTypeRepository.findAll();

        model.addAttribute("roomTypes", types);
        return "admin/room-types/index";
    }

    @GetMapping("/create")
    public String create(Model model) {
        model.addAttribute("roomType", new RoomType());
        return "admin/room-types/form";
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Long id, Model model) {
        RoomType type = roomTypeRepository.findById(id).orElseThrow();
        model.addAttribute("roomType", type);
        return "admin/room-types/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute RoomType roomType, RedirectAttributes redirectAttributes) {
        // Tự động đặt mô tả nếu trống
        if (roomType.getDescription() == null || roomType.getDescription().trim().isEmpty()) {
            roomType.setDescription("Không có mô tả");
        }

        if (roomType.getId() == null || roomType.getColorCode() == null) {
            String randomColor = ROOM_TYPE_COLORS[new java.util.Random().nextInt(ROOM_TYPE_COLORS.length)];
            roomType.setColorCode(randomColor);
        }
        roomTypeRepository.save(roomType);
        redirectAttributes.addFlashAttribute("successMessage", "Lưu loại phòng thành công!");
        return "redirect:/admin/room-types";
    }

    @GetMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            roomTypeRepository.deleteById(id);
            redirectAttributes.addFlashAttribute("successMessage", "Xóa loại phòng thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể xóa do loại phòng đang được sử dụng!");
        }
        return "redirect:/admin/room-types";
    }
}
