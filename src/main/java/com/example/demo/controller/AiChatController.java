package com.example.demo.controller;

import com.example.demo.model.Homestay;
import com.example.demo.repository.HomestayRepository;
import com.example.demo.service.GeminiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private static final Logger log = LoggerFactory.getLogger(AiChatController.class);

    @Autowired
    private GeminiService geminiService;

    @Autowired
    private HomestayRepository homestayRepository;

    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Map<String, String> request) {
        String message = request.get("message");
        log.info("[CHAT] Incoming message: {}", message);

        if (message == null || message.trim().isEmpty()) {
            return Map.of("success", false, "error", "Tin nhắn không được để trống");
        }

        String normalized = message.toLowerCase();
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);

        // 1. Kiểm tra lời chào
        if (isGreeting(normalized)) {
            response.put("type", "greeting");
            response.put("message",
                    "Xin chào! 👋 Tôi là trợ lý ảo của TripAI. Tôi có thể giúp bạn tìm kiếm Homestay tuyệt vời, tư vấn đặt phòng hoặc giải đáp các thắc mắc về chuyến đi. Bạn muốn tìm Homestay ở đâu? 😊");
            response.put("data", Collections.emptyList());
            return response;
        }

        // 2. Xử lý yêu cầu Homestay nổi bật
        if (isFeaturedRequest(normalized)) {
            log.info("[CHAT] Featured request detected");
            List<Homestay> featured = homestayRepository.findByIsFeaturedTrue();
            response.put("type", "homestay");
            response.put("message", "Đây là danh sách các Homestay nổi bật nhất tại TripAI mà tôi gợi ý cho bạn! 🌟");
            response.put("data", simplifyHomestays(featured));
            return response;
        }

        // 3. Sử dụng AI để bóc tách Ý định (Intent) và Địa điểm (Location)
        Map<String, String> aiExtractions = geminiService.extractIntentAndLocation(message);
        String aiIntent = aiExtractions.get("intent");
        String aiLocation = aiExtractions.get("location");
        log.info("[CHAT] AI Extraction - Intent: {}, Location: {}", aiIntent, aiLocation);

        // Logic bổ sung: Kiểm tra từ khóa thời tiết cứng nếu AI fail hoặc trả về OTHER
        boolean hasWeatherKeyword = normalized.contains("thời tiết") || normalized.contains("mưa")
                || normalized.contains("nắng") || normalized.contains("nhiệt độ");
        if (hasWeatherKeyword && !"WEATHER".equals(aiIntent)) {
            aiIntent = "WEATHER";
            log.info("[CHAT] Forced WEATHER intent by keyword");
        }

        // Nếu thông tin bóc tách địa điểm rỗng, thử dùng logic cứng để cứu vãn
        if (aiLocation == null || "NONE".equalsIgnoreCase(aiLocation)) {
            aiLocation = extractLocation(normalized);
            log.info("[CHAT] Location fall-back: {}", aiLocation);
        }

        // 4. Xử lý theo Ý định (Intent)
        if ("WEATHER".equals(aiIntent)) {
            log.info("[CHAT] Calling weather service for: {}", aiLocation);
            String weatherMsg = geminiService.getWeatherInfo(aiLocation);
            response.put("type", "text");
            response.put("message", weatherMsg);
            response.put("data", Collections.emptyList());
            return response;
        }

        if ("SEARCH".equals(aiIntent) || aiLocation != null) {
            if (aiLocation != null) {
                log.info("[CHAT] Searching homestays for: {}", aiLocation);
                List<Homestay> found = homestayRepository.searchByLocation(aiLocation, aiLocation);
                if (!found.isEmpty()) {
                    response.put("type", "homestay");
                    response.put("message",
                            "Tôi đã tìm thấy một số Homestay tuyệt vời tại " + aiLocation + " cho bạn đây! 🏡");
                    response.put("data", simplifyHomestays(found));
                    response.put("filters", Map.of("location", aiLocation));
                    return response;
                }
            }
        }

        // 5. Nếu không khớp các lệnh cụ thể, sử dụng Gemini AI để trả lời tự nhiên
        log.info("[CHAT] Falling back to natural language AI");
        String aiResponse = geminiService.generateResponse(message);
        response.put("type", "text");
        response.put("message", aiResponse);
        response.put("data", Collections.emptyList());

        return response;
    }

    @GetMapping("/weather")
    public Map<String, Object> getWeather(@RequestParam String city) {
        log.info("[WEATHER] Widget request for: {}", city);
        String finalCity = city;

        // Luôn thử bóc tách địa danh từ câu nhập vào trước bằng từ khóa
        String keywordLocation = extractLocation(city.toLowerCase());
        if (keywordLocation != null) {
            finalCity = keywordLocation;
            log.info("[WEATHER] Keyword extraction found: {}", finalCity);
        } else if (city.trim().split("\\s+").length > 1) {
            // Nếu không ra bằng từ khóa và là một câu dài, hỏi AI
            Map<String, String> aiResult = geminiService.extractIntentAndLocation(city);
            if (aiResult.get("location") != null && !"NONE".equalsIgnoreCase(aiResult.get("location"))) {
                finalCity = aiResult.get("location");
                log.info("[WEATHER] AI extraction found: {}", finalCity);
            }
        }

        log.info("[WEATHER] Final city for lookup: {}", finalCity);
        String result = geminiService.getWeatherInfo(finalCity);
        return Map.of("success", true, "message", result);
    }

    private boolean isGreeting(String msg) {
        List<String> keywords = List.of("xin chào", "hello", "chào", "hi", "hey", "bắt đầu");
        return keywords.stream().anyMatch(msg::contains);
    }

    private boolean isFeaturedRequest(String msg) {
        return (msg.contains("nổi bật") || msg.contains("hàng đầu") || msg.contains("tốt nhất")
                || msg.contains("featured"));
    }

    private String extractLocation(String msg) {
        Map<String, String> locationMap = new HashMap<>();
        locationMap.put("đà lạt", "Đà Lạt");
        locationMap.put("vũng tàu", "Vũng Tàu");
        locationMap.put("đà nẵng", "Đà Nẵng");
        locationMap.put("hà nội", "Hà Nội");
        locationMap.put("hồ chí minh", "Hồ Chí Minh");
        locationMap.put("sài gòn", "Hồ Chí Minh");
        locationMap.put("phú quốc", "Phú Quốc");
        locationMap.put("nha trang", "Nha Trang");
        locationMap.put("hội an", "Hội An");
        locationMap.put("sapa", "Sa Pa");
        locationMap.put("sa pa", "Sa Pa");
        locationMap.put("huế", "Huế");
        locationMap.put("phan thiết", "Phan Thiết");
        locationMap.put("quy nhơn", "Quy Nhơn");
        locationMap.put("mũi né", "Mũi Né");
        locationMap.put("cần thơ", "Cần Thơ");
        locationMap.put("cát bà", "Cát Bà");
        locationMap.put("hải phòng", "Hải Phòng");
        locationMap.put("hạ long", "Hạ Long");
        locationMap.put("quảng ninh", "Quảng Ninh");
        locationMap.put("quảng nam", "Quảng Nam");
        locationMap.put("hải dương", "Hải Dương");
        locationMap.put("yên bái", "Yên Bái");
        locationMap.put("mộc châu", "Mộc Châu");
        locationMap.put("tam đảo", "Tam Đảo");

        for (Map.Entry<String, String> entry : locationMap.entrySet()) {
            if (msg.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private List<Map<String, Object>> simplifyHomestays(List<Homestay> homestays) {
        return homestays.stream().limit(5).map(h -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", h.getId());
            map.put("name", h.getName());
            map.put("city", h.getCity());
            map.put("rating", h.getAverageRating());
            map.put("image", h.getImages() != null ? h.getImages().split(",")[0] : null);
            return map;
        }).collect(Collectors.toList());
    }
}
