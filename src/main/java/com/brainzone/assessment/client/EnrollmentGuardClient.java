package com.brainzone.assessment.client;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.brainzone.assessment.dto.response.EnrollmentCheckResponse;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Cổng bảo vệ Resilience4j (CircuitBreaker + Retry) cho lời gọi đồng bộ sang Enrollment Service (DES-SRV-05 §6.3).
 * Áp dụng triết lý Fail-Closed tuyệt đối: trả 503 ENROLLMENT_SERVICE_UNAVAILABLE khi mạch mở, timeout hoặc lỗi kết nối.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EnrollmentGuardClient {

    public static final String CIRCUIT_BREAKER_NAME = "assessmentToEnrollment";

    private final EnrollmentClient enrollmentClient;

    @CircuitBreaker(name = CIRCUIT_BREAKER_NAME, fallbackMethod = "checkEnrollmentFallback")
    @Retry(name = CIRCUIT_BREAKER_NAME)
    public EnrollmentCheckResponse checkEnrollmentWithResilience(UUID studentId, UUID courseId, UUID quizId) {
        var response = enrollmentClient.checkEnrollment(studentId, courseId, quizId);
        if (response == null || response.getBody() == null) {
            throw new AssessmentException(AssessmentErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE);
        }
        return response.getBody();
    }

    public EnrollmentCheckResponse checkEnrollmentFallback(UUID studentId, UUID courseId, UUID quizId, Throwable ex) {
        if (ex instanceof AssessmentException ae) {
            throw ae;
        }
        if (ex instanceof CallNotPermittedException) {
            log.error("CircuitBreaker '{}' is OPEN while verifying student={} course={} quiz={}",
                    CIRCUIT_BREAKER_NAME, studentId, courseId, quizId);
        } else {
            log.error("Enrollment Service call failed (Fail-Closed) for student={} course={} quiz={}: {}",
                    studentId, courseId, quizId, ex.getMessage());
        }
        throw new AssessmentException(AssessmentErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE);
    }
}
