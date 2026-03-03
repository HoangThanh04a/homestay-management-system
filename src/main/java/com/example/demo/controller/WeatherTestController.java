package com.example.demo.controller;

import com.example.demo.service.GeminiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/test-weather")
public class WeatherTestController {

    @Autowired
    private GeminiService geminiService;

    @GetMapping
    public String testPage(@RequestParam(name = "city", required = false) String city, Model model) {
        if (city != null && !city.isBlank()) {
            String result = geminiService.getWeatherInfo(city);
            model.addAttribute("weatherResult", result);
            model.addAttribute("city", city);
        }
        return "admin/weather-test";
    }
}
