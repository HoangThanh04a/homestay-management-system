package com.example.demo.controller.admin;

import com.example.demo.model.Homestay;
import com.example.demo.model.Homestay.VerificationStatus;
import com.example.demo.model.Homestay.HomestayStatus;
import com.example.demo.repository.HomestayRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.AmenityRepository;
import com.example.demo.service.AmenityService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Optional;

@Controller
@RequestMapping("/admin/homestays")
public class AdminHomestayController {

    private static final Logger logger = LoggerFactory.getLogger(AdminHomestayController.class);

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AmenityRepository amenityRepository;

    @Autowired
    private AmenityService amenityService;

    @Autowired
    private com.example.demo.service.FileUploadService fileUploadService;

    // Xem danh sách
    @GetMapping
    public String listHomestays(@RequestParam(required = false) VerificationStatus status, Model model) {
        if (status != null) {
            model.addAttribute("homestays", homestayRepository.findByVerificationStatus(status));
            model.addAttribute("currentStatus", status);
        } else {
            model.addAttribute("homestays", homestayRepository.findAll());
        }
        return "admin/homestays/index";
    }

    // Form thêm mới
    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("homestay", new Homestay());
        model.addAttribute("hosts", userRepository.findAll()); // Ideally filter by Role.HOMESTAY
        model.addAttribute("allAmenities", amenityRepository.findAll());
        return "admin/homestays/create";
    }

    // Xử lý thêm mới
    @PostMapping("/create")
    public String createHomestay(@Valid @ModelAttribute Homestay homestay,
            BindingResult result,
            @RequestParam(value = "imageFiles", required = false) org.springframework.web.multipart.MultipartFile[] imageFiles,
            RedirectAttributes redirectAttributes,
            Model model) {
        if (result.hasErrors()) {
            model.addAttribute("hosts", userRepository.findAll());
            model.addAttribute("allAmenities", amenityRepository.findAll());
            return "admin/homestays/create";
        }

        try {
            if (imageFiles != null && imageFiles.length > 0) {
                java.util.List<String> imageUrls = new java.util.ArrayList<>();
                for (org.springframework.web.multipart.MultipartFile file : imageFiles) {
                    if (!file.isEmpty()) {
                        imageUrls.add(fileUploadService.saveFile(file));
                    }
                }
                if (!imageUrls.isEmpty()) {
                    homestay.setImages(String.join(",", imageUrls));
                }
            }
        } catch (java.io.IOException e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi lưu ảnh: " + e.getMessage());
        }

        homestayRepository.save(homestay);
        redirectAttributes.addFlashAttribute("success", "Thêm Homestay thành công!");
        return "redirect:/admin/homestays";
    }

    // Xem chi tiết & Form Edit (Dùng Modal Edit)
    // Nhưng vì Homestay quá nhiều trường, ta có thể dùng trang riêng hoặc Modal
    // lớn.
    // Ở đây tôi dùng Modal Edit trong trang index cho đồng bộ với Amenities.

    // Xác minh (Approve/Reject)
    @PostMapping("/verify/{id}")
    public String verifyHomestay(@PathVariable Long id,
            @RequestParam String action,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {
        Optional<Homestay> homestayOpt = homestayRepository.findById(id);
        if (homestayOpt.isPresent()) {
            Homestay homestay = homestayOpt.get();

            if ("APPROVE".equals(action)) {
                homestay.setVerificationStatus(VerificationStatus.VERIFIED);
                homestay.setStatus(HomestayStatus.ACTIVE);
                homestay.setVerifiedAt(LocalDateTime.now());
            } else {
                homestay.setVerificationStatus(VerificationStatus.REJECTED);
                homestay.setStatus(HomestayStatus.INACTIVE);
            }

            homestay.setVerificationNotes(notes);
            homestayRepository.save(homestay);
            redirectAttributes.addFlashAttribute("success", "Đã cập nhật trạng thái Homestay thành công!");
        } else {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy Homestay!");
        }
        return "redirect:/admin/homestays";
    }

    // Xóa (Dùng Post cho bảo mật)
    @PostMapping("/delete/{id}")
    public String deleteHomestay(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            homestayRepository.deleteById(id);
            redirectAttributes.addFlashAttribute("success", "Xóa Homestay thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa Homestay này vì có dữ liệu liên quan!");
        }
        return "redirect:/admin/homestays";
    }

    // API Lấy chi tiết cho AJAX
    @GetMapping("/api/detail/{id}")
    @ResponseBody
    public org.springframework.http.ResponseEntity<Homestay> getHomestayDetail(@PathVariable Long id) {
        logger.info("Fetching homestay detail for ID: {}", id);
        return homestayRepository.findById(id)
                .map(org.springframework.http.ResponseEntity::ok)
                .orElse(org.springframework.http.ResponseEntity.notFound().build());
    }

    // Làm nổi bật / Bỏ nổi bật
    @PostMapping("/toggle-featured/{id}")
    public String toggleFeatured(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Optional<Homestay> homestayOpt = homestayRepository.findById(id);
        if (homestayOpt.isPresent()) {
            Homestay homestay = homestayOpt.get();
            boolean newState = !Boolean.TRUE.equals(homestay.getIsFeatured());
            homestay.setIsFeatured(newState);
            homestayRepository.save(homestay);

            String status = newState ? "NỔI BẬT" : "THƯỜNG";
            redirectAttributes.addFlashAttribute("success",
                    "Đã cập nhật trạng thái " + status + " cho homestay " + homestay.getName());
        } else {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy homestay!");
        }
        return "redirect:/admin/homestays";
    }
}
