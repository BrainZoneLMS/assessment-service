package com.brainzone.assessment.client;

import com.brainzone.assessment.dto.response.EnrollmentCheckResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;
import java.util.UUID;

@FeignClient(name = "enrollment-service", url = "${services.enrollment.url}")
public interface EnrollmentClient {

    @GetMapping("/api/v1/enrollments/ping")
    ResponseEntity<Map<String, Object>> ping();

    @GetMapping("/internal/enrollments/check")
    ResponseEntity<EnrollmentCheckResponse> checkEnrollment(
        @RequestParam("studentId") UUID studentId,
        @RequestParam("courseId") UUID courseId,
        @RequestParam(value = "quizId", required = false) UUID quizId
    );
}