package com.brainzone.assessment.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.brainzone.assessment.entity.OutboxEvent;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.enums.OutboxStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.common.context.UserContextHolder;
import com.lms.common.event.DomainEventEnvelope;

import lombok.RequiredArgsConstructor;

/**
 * Khởi tạo bản ghi OutboxEvent với chuẩn DomainEventEnvelope 7 trường (ADR-001, DES-SRV-05 §6.1).
 */
@Component
@RequiredArgsConstructor
public class QuizSubmittedEventFactory {

    public static final String EVENT_TYPE_QUIZ_SUBMITTED = "QUIZ_SUBMITTED";
    public static final String PRODUCER_NAME = "assessment-service";
    public static final String AGGREGATE_TYPE_QUIZ_ATTEMPT = "QUIZ_ATTEMPT";
    public static final String ROUTING_KEY_QUIZ_SUBMITTED = "assessment.quiz.submitted";

    private final ObjectMapper objectMapper;

    public OutboxEvent createOutboxEvent(
            QuizAttempt attempt,
            Quiz quiz,
            BigDecimal scorePercent,
            BigDecimal maxScore,
            boolean passed,
            BigDecimal bestScore,
            boolean isBestScoreUpdated,
            boolean isAutoSubmitted,
            Instant submittedAt
    ) {
        String correlationId = UserContextHolder.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        String studentEmail = UserContextHolder.getEmail();

        QuizSubmittedEventPayload payload = QuizSubmittedEventPayload.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .courseId(quiz.getCourseId())
                .studentId(attempt.getStudentId())
                .studentEmail(studentEmail)
                .attemptNumber(attempt.getAttemptNumber())
                .score(scorePercent)
                .maxScore(maxScore)
                .scorePercent(scorePercent)
                .passed(passed)
                .bestScore(bestScore)
                .isBestScoreUpdated(isBestScoreUpdated)
                .isAutoSubmitted(isAutoSubmitted)
                .submittedAt(submittedAt)
                .build();

        DomainEventEnvelope<QuizSubmittedEventPayload> envelope = DomainEventEnvelope.of(
                EVENT_TYPE_QUIZ_SUBMITTED,
                PRODUCER_NAME,
                correlationId,
                attempt.getId().toString(),
                payload
        );

        try {
            String envelopeJson = objectMapper.writeValueAsString(envelope);
            return OutboxEvent.builder()
                    .aggregateType(AGGREGATE_TYPE_QUIZ_ATTEMPT)
                    .aggregateId(attempt.getId())
                    .eventType(EVENT_TYPE_QUIZ_SUBMITTED)
                    .payload(envelopeJson)
                    .status(OutboxStatus.PENDING)
                    .build();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể serialize DomainEventEnvelope cho attempt " + attempt.getId(), e);
        }
    }
}
