package com.example.demo.controller.admin;

import com.example.demo.model.Room;
import com.example.demo.repository.RoomTypeRepository;
import com.example.demo.repository.HomestayRepository;
import com.example.demo.repository.RoomRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin/rooms")
public class AdminRoomController {

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private RoomTypeRepository roomTypeRepository;

    @GetMapping
    public String index(Model model) {
        List<Room> rooms = roomRepository.findAll();
        model.addAttribute("rooms", rooms);
        return "admin/rooms/index";
    }

    @GetMapping("/create")
    public String create(Model model) {
        model.addAttribute("room", new Room());
        model.addAttribute("homestays", homestayRepository.findAll());
        model.addAttribute("roomTypes", roomTypeRepository.findAll());
        return "admin/rooms/form";
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        Room room = roomRepository.findById(id).orElse(null);
        if (room == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy phòng!");
            return "redirect:/admin/rooms";
        }
        model.addAttribute("room", room);
        model.addAttribute("homestays", homestayRepository.findAll());
        model.addAttribute("roomTypes", roomTypeRepository.findAll());
        return "admin/rooms/form";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute Room room, RedirectAttributes redirectAttributes) {
        roomRepository.save(room);
        redirectAttributes.addFlashAttribute("successMessage", "Lưu thông tin phòng thành công!");
        return "redirect:/admin/rooms";
    }

    @GetMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            roomRepository.deleteById(id);
            redirectAttributes.addFlashAttribute("successMessage", "Xóa phòng thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể xóa phòng! Có thể đang có dữ liệu liên quan.");
        }
        return "redirect:/admin/rooms";
    }
}
