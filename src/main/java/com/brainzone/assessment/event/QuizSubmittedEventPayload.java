package com.brainzone.assessment.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import lombok.Builder;

/**
 * Payload ECST chuẩn hóa của sự kiện QUIZ_SUBMITTED theo DES-SRV-05 §6.1.
 */
@Builder
public record QuizSubmittedEventPayload(
        UUID attemptId,
        UUID quizId,
        UUID courseId,
        UUID studentId,
        String studentEmail,
        Integer attemptNumber,
        BigDecimal score,
        BigDecimal maxScore,
        BigDecimal scorePercent,
        Boolean passed,
        BigDecimal bestScore,
        Boolean isBestScoreUpdated,
        Boolean isAutoSubmitted,
        Instant submittedAt
) {}
