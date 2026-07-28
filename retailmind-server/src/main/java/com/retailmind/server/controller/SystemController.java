package com.retailmind.server.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/system")
public class SystemController {

    @Value("${spring.application.name}")
    private String applicationName;

    @GetMapping("/ping")
    public Map<String, Object> ping() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("application", applicationName);
        result.put("message", "RetailMind Java service is running.");
        result.put("time", OffsetDateTime.now());
        return result;
    }
}
