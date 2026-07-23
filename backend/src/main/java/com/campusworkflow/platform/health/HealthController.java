package com.campusworkflow.platform.health;

import com.campusworkflow.common.api.ApiResponse;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.health.SystemHealth;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    private final HealthEndpoint healthEndpoint;

    public HealthController(HealthEndpoint healthEndpoint) {
        this.healthEndpoint = healthEndpoint;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> health() {
        var health = healthEndpoint.health();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", health.getStatus().getCode());
        if (health instanceof SystemHealth systemHealth) {
            result.put("components", systemHealth.getComponents().keySet());
        }
        return ApiResponse.success(result);
    }
}

