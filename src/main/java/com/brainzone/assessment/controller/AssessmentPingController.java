package com.brainzone.assessment.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.brainzone.assessment.client.EnrollmentClient;

import lombok.RequiredArgsConstructor;

@RestController 
@RequestMapping("/api/v1/assessments")
@RequiredArgsConstructor 
public class AssessmentPingController {
    private final EnrollmentClient enrollmentClient;

    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "assessment-service");
        response.put("port", 8084);
        response.put("status", "UP");

        try {
            ResponseEntity<Map<String, Object>> enrollmentResponse = enrollmentClient.ping();
            response.put("enrollment_service_ping", enrollmentResponse.getBody());
        } catch (Exception e) {
            response.put("enrollment_service_ping", "FAILED: " + e.getMessage());
        }

        return ResponseEntity.ok(response);
    }
}