package com.example.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class GeminiService {
    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    @Value("${gemini.api-key}")
    private String apiKey;

    @Value("${gemini.api-url}")
    private String apiUrl;

    @Value("${weather.openmeteo.api-url}")
    private String openMeteoUrl;

    @Value("${weather.openmeteo.geocoding-url}")
    private String geocodingUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * System Instruction giúp AI hiểu vai trò của nó.
     */
    private static final String SYSTEM_INSTRUCTION = "Bạn là trợ lý ảo thông minh của TripAI - hệ thống đặt phòng Homestay hàng đầu. "
            +
            "Nhiệm vụ của bạn là hỗ trợ khách hàng tìm kiếm thông tin về homestay, tư vấn đặt phòng, " +
            "giải đáp các thắc mắc về dịch vụ, chính sách của TripAI một cách thân thiện, chuyên nghiệp và nhiệt tình. "
            +
            "Hãy trả lời bằng tiếng Việt.";

    public String generateResponse(String userMessage) {
        try {
            String url = apiUrl + "?key=" + apiKey;

            // 1. Cấu hình nội dung chat (Contents)
            Map<String, Object> userPart = Map.of("text", userMessage);
            Map<String, Object> content = Map.of(
                    "role", "user",
                    "parts", Collections.singletonList(userPart));

            // 2. Cấu hình System Instruction
            Map<String, Object> systemInstruction = Map.of(
                    "parts", Collections.singletonList(Map.of("text", SYSTEM_INSTRUCTION)));

            // 3. Cấu hình Generation (Thông số tạo văn bản)
            Map<String, Object> generationConfig = new HashMap<>();
            generationConfig.put("temperature", 0.7);
            generationConfig.put("topK", 40);
            generationConfig.put("topP", 0.95);
            generationConfig.put("maxOutputTokens", 2048);

            // 4. Cấu hình Safety Settings (Giảm bớt bộ lọc để tránh bị chặn nhầm)
            List<Map<String, String>> safetySettings = List.of(
                    Map.of("category", "HARM_CATEGORY_HATE_SPEECH", "threshold", "BLOCK_NONE"),
                    Map.of("category", "HARM_CATEGORY_DANGEROUS_CONTENT", "threshold", "BLOCK_NONE"),
                    Map.of("category", "HARM_CATEGORY_SEXUALLY_EXPLICIT", "threshold", "BLOCK_MEDIUM_AND_ABOVE"),
                    Map.of("category", "HARM_CATEGORY_HARASSMENT", "threshold", "BLOCK_NONE"));

            // Gom tất cả vào Body
            Map<String, Object> body = new HashMap<>();
            body.put("contents", Collections.singletonList(content));
            body.put("system_instruction", systemInstruction);
            body.put("generationConfig", generationConfig);
            body.put("safetySettings", safetySettings);

            // Headers
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            // Gửi request
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    (Class<Map<String, Object>>) (Class) Map.class);

            Map<String, Object> responseBody = response.getBody();

            if (response.getStatusCode() == HttpStatus.OK && responseBody != null) {
                List<?> candidates = (List<?>) responseBody.get("candidates");
                if (candidates != null && !candidates.isEmpty()) {
                    Map<?, ?> firstCandidate = (Map<?, ?>) candidates.get(0);
                    Map<?, ?> resContent = (Map<?, ?>) firstCandidate.get("content");

                    if (resContent != null) {
                        List<?> parts = (List<?>) resContent.get("parts");
                        if (parts != null && !parts.isEmpty()) {
                            Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);
                            return (String) firstPart.get("text");
                        }
                    } else {
                        log.warn("Gemini blocked the response. FinishReason: {}", firstCandidate.get("finishReason"));
                        return "Tôi xin lỗi, nội dung này không thể được hiển thị do chính sách an toàn.";
                    }
                }
            }
            return "Rất tiếc, tôi không thể tìm ra câu trả lời lúc này.";

        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            log.error("Gemini API Error ({}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            return "Hệ thống AI đang bảo trì hoặc gặp sự cố kỹ thuật. Vui lòng thử lại sau.";
        } catch (Exception e) {
            log.error("Gemini Service Error", e);
            return "Đã xảy ra lỗi không mong muốn khi xử lý yêu cầu của bạn.";
        }
    }

    /**
     * Sử dụng AI để bóc tách Ý định (Intent) và Địa điểm (Location) từ câu hỏi của
     * người dùng.
     */
    public Map<String, String> extractIntentAndLocation(String userMessage) {
        log.info("[AI] Extracting intent from: {}", userMessage);
        try {
            String extractionPrompt = String.format(
                    "Phân tích câu sau: \"%s\". \n" +
                            "Xác định người dùng muốn gì: \n" +
                            "1. Tìm Homestay/phòng (SEARCH) \n" +
                            "2. Hỏi thời tiết (WEATHER) \n" +
                            "3. Khác (OTHER) \n" +
                            "Trả về duy nhất JSON: { \"intent\": \"SEARCH|WEATHER|OTHER\", \"location\": \"Tên địa điểm hoặc NONE\" }",
                    userMessage);

            String aiJson = generateResponseRaw(extractionPrompt);
            log.info("[AI] Raw Extraction Response: {}", aiJson);
            aiJson = aiJson.replaceAll("```json", "").replaceAll("```", "").trim();

            Map<String, String> result = new HashMap<>();
            if (aiJson.contains("SEARCH"))
                result.put("intent", "SEARCH");
            else if (aiJson.contains("WEATHER"))
                result.put("intent", "WEATHER");
            else
                result.put("intent", "OTHER");

            if (aiJson.contains("\"location\"")) {
                int start = aiJson.indexOf("\"location\":") + 11;
                int firstQuote = aiJson.indexOf("\"", start);
                int lastQuote = aiJson.indexOf("\"", firstQuote + 1);
                if (firstQuote != -1 && lastQuote != -1) {
                    String loc = aiJson.substring(firstQuote + 1, lastQuote);
                    result.put("location", "NONE".equalsIgnoreCase(loc) || loc.isEmpty() ? null : loc);
                }
            }
            log.info("[AI] Parsed Intent: {}, Location: {}", result.get("intent"), result.get("location"));
            return result;
        } catch (Exception e) {
            log.error("[AI] Error extracting intent", e);
            return Collections.emptyMap();
        }
    }

    /**
     * Lấy thông tin thời tiết từ Open-Meteo
     */
    public String getWeatherInfo(String city) {
        log.info("[WEATHER] Fetching weather for city: {}", city);
        try {
            if (city == null || city.trim().isEmpty() || "NONE".equalsIgnoreCase(city)) {
                city = "Hồ Chí Minh";
            }

            // 1. Geocoding: Tên thành phố -> Tọa độ
            String geoUrl = String.format("%s?name=%s&count=1&language=vi&format=json",
                    geocodingUrl, java.net.URLEncoder.encode(city, "UTF-8"));

            log.info("[WEATHER] Geocoding request: {}", geoUrl);
            ResponseEntity<Map<String, Object>> geoResponse = restTemplate.exchange(
                    geoUrl, HttpMethod.GET, null, (Class<Map<String, Object>>) (Class) Map.class);

            Map<String, Object> geoBody = geoResponse.getBody();
            if (geoBody == null || !geoBody.containsKey("results")) {
                return "Tôi không tìm thấy địa danh '" + city
                        + "'. Bạn có thể cung cấp tên thành phố chính xác hơn không?";
            }

            List<?> results = (List<?>) geoBody.get("results");
            if (results == null || results.isEmpty()) {
                return "Rất tiếc, tôi không tìm thấy thông tin cho '" + city + "'.";
            }

            Map<?, ?> topResult = (Map<?, ?>) results.get(0);
            double lat = Double.parseDouble(topResult.get("latitude").toString());
            double lon = Double.parseDouble(topResult.get("longitude").toString());
            String resolvedName = topResult.get("name").toString();

            // 2. Fetch Weather using Coordinates
            String weatherUrl = String.format(
                    "%s?latitude=%f&longitude=%f&current=temperature_2m,wind_speed_10m,weather_code&wind_speed_unit=ms",
                    openMeteoUrl, lat, lon);

            log.info("[WEATHER] Open-Meteo request: {}", weatherUrl);
            ResponseEntity<Map<String, Object>> weatherResponse = restTemplate.exchange(
                    weatherUrl, HttpMethod.GET, null, (Class<Map<String, Object>>) (Class) Map.class);

            Map<String, Object> weatherBody = weatherResponse.getBody();
            if (weatherBody == null || !weatherBody.containsKey("current")) {
                throw new Exception("Empty weather data body");
            }

            Map<?, ?> current = (Map<?, ?>) weatherBody.get("current");
            double temp = Double.parseDouble(current.get("temperature_2m").toString());
            double wind = Double.parseDouble(current.get("wind_speed_10m").toString());
            int code = Integer.parseInt(current.get("weather_code").toString());

            String desc = getWeatherDescription(code);

            return String.format(
                    "Dự báo thời tiết tại %s hiện tại là %.1f°C, %s. Sức gió khoảng %.1f m/s. Đây là điều kiện tuyệt vời để đặt Homestay và nghỉ dưỡng đấy! 😊",
                    resolvedName, temp, desc, wind);

        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            log.error("Weather API HTTP Error for city: {}. Status: {}, Body: {}", city, e.getStatusCode(),
                    e.getResponseBodyAsString());
            return "Hệ thống thời tiết Open-Meteo đang bận. Vui lòng thử lại sau chút ít!";
        } catch (Exception e) {
            log.error("Weather API Unexpected Error for city: " + city, e);
            return "Đã có một sự cố nhỏ khi tra cứu thời tiết '" + city + "'. Bạn muốn hỏi thêm gì khác không?";
        }
    }

    private String getWeatherDescription(int code) {
        // WMO Weather interpretation codes (WW)
        // https://open-meteo.com/en/docs
        if (code == 0)
            return "trời quang đãng";
        if (code <= 3)
            return "trời có mây";
        if (code <= 48)
            return "có sương mù";
        if (code <= 55)
            return "có mưa phùn nhẹ";
        if (code <= 65)
            return "có mưa";
        if (code <= 77)
            return "có tuyết rơi";
        if (code <= 82)
            return "có mưa rào";
        if (code <= 86)
            return "có mưa tuyết";
        if (code <= 99)
            return "có dông bão";
        return "thời tiết ổn định";
    }

    /**
     * Helper để gọi AI lấy kết quả thô (không qua định dạng chat)
     */
    private String generateResponseRaw(String prompt) {
        log.info("[AI] Calling Raw Gemini with prompt: {}", prompt);
        try {
            String url = apiUrl + "?key=" + apiKey;
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of("temperature", 0.1, "maxOutputTokens", 100));
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(url, HttpMethod.POST, entity,
                    (Class<Map<String, Object>>) (Class) Map.class);
            Map<String, Object> responseBody = response.getBody();
            if (responseBody != null) {
                List<?> candidates = (List<?>) responseBody.get("candidates");
                if (candidates != null && !candidates.isEmpty()) {
                    Map<?, ?> firstCandidate = (Map<?, ?>) candidates.get(0);
                    Map<?, ?> resContent = (Map<?, ?>) firstCandidate.get("content");
                    if (resContent != null) {
                        List<?> parts = (List<?>) resContent.get("parts");
                        if (parts != null && !parts.isEmpty()) {
                            return (String) ((Map<?, ?>) parts.get(0)).get("text");
                        }
                    }
                }
            }
            log.warn("[AI] Empty response from Raw Gemini");
            return "{}";
        } catch (Exception e) {
            log.error("[AI] Error in Raw Gemini call", e);
            return "{}";
        }
    }
}
