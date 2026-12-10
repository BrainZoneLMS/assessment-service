package com.brainzone.assessment.scheduler;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionOperations;

import com.brainzone.assessment.client.EnrollmentClient;
import com.brainzone.assessment.client.EnrollmentGuardClient;
import com.brainzone.assessment.config.RabbitMqConfig;
import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.OutboxEvent;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.entity.StudentAnswer;
import com.brainzone.assessment.enums.AttemptStatus;
import com.brainzone.assessment.enums.OutboxStatus;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.enums.QuizStatus;
import com.brainzone.assessment.event.QuizSubmittedEventFactory;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.OutboxEventRepository;
import com.brainzone.assessment.repository.QuizAttemptRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.StudentAnswerRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentP1Test {

    @Mock
    private QuizAttemptRepository quizAttemptRepository;
    @Mock
    private QuizQuestionRepository quizQuestionRepository;
    @Mock
    private StudentAnswerRepository studentAnswerRepository;
    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private EnrollmentClient enrollmentClient;

    private ObjectMapper objectMapper;
    private QuizSubmittedEventFactory eventFactory;

    static class RecordingRabbitTemplate extends RabbitTemplate {
        String lastExchange;
        String lastRoutingKey;
        Message lastMessage;
        RuntimeException failWith;

        @Override
        public void send(String exchange, String routingKey, Message message) {
            if (failWith != null) {
                throw failWith;
            }
            this.lastExchange = exchange;
            this.lastRoutingKey = routingKey;
            this.lastMessage = message;
        }
    }

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        eventFactory = new QuizSubmittedEventFactory(objectMapper);
    }

    @Test
    @DisplayName("P1-5: Timeout Sweeper chấm các câu đã lưu, chuyển TIMED_OUT và ghi DomainEventEnvelope 7 trường vào outbox_events")
    void timeoutSweeper_GradesSavedAnswersMarksTimedOutAndWritesOutboxEnvelope() throws Exception {
        UUID quizId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        Instant expiredAt = Instant.now().minusSeconds(60);

        Quiz quiz = Quiz.builder()
                .id(quizId)
                .courseId(courseId)
                .title("Final Exam")
                .durationMinutes(15)
                .passingScorePercent(new BigDecimal("50.00"))
                .maxRetakes(3)
                .status(QuizStatus.PUBLISHED)
                .build();

        UUID correctAns1 = UUID.randomUUID();
        UUID wrongAns1 = UUID.randomUUID();
        Question q1 = Question.builder()
                .id(UUID.randomUUID())
                .questionText("Q1")
                .questionType(QuestionType.SINGLE_CHOICE)
                .answers(List.of(
                        Answer.builder().id(correctAns1).answerText("Right").isCorrect(true).displayOrder(1).build(),
                        Answer.builder().id(wrongAns1).answerText("Wrong").isCorrect(false).displayOrder(2).build()
                ))
                .build();

        UUID correctAns2 = UUID.randomUUID();
        Question q2 = Question.builder()
                .id(UUID.randomUUID())
                .questionText("Q2")
                .questionType(QuestionType.SINGLE_CHOICE)
                .answers(List.of(
                        Answer.builder().id(correctAns2).answerText("Right").isCorrect(true).displayOrder(1).build()
                ))
                .build();

        QuizQuestion qq1 = QuizQuestion.builder().id(UUID.randomUUID()).quiz(quiz).question(q1).questionOrder(1).points(BigDecimal.ONE).build();
        QuizQuestion qq2 = QuizQuestion.builder().id(UUID.randomUUID()).quiz(quiz).question(q2).questionOrder(2).points(BigDecimal.ONE).build();

        QuizAttempt expiredAttempt = QuizAttempt.builder()
                .id(attemptId)
                .quiz(quiz)
                .studentId(studentId)
                .attemptNumber(1)
                .status(AttemptStatus.IN_PROGRESS)
                .expiresAt(expiredAt)
                .build();

        // Học viên đã lưu câu 1 đúng, chưa làm câu 2
        StudentAnswer savedQ1 = StudentAnswer.builder()
                .id(UUID.randomUUID())
                .attempt(expiredAttempt)
                .question(q1)
                .selectedAnswerIds("[\"" + correctAns1 + "\"]")
                .build();

        when(quizAttemptRepository.findTop50ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(eq(AttemptStatus.IN_PROGRESS), any(Instant.class)))
                .thenReturn(List.of(expiredAttempt));
        when(quizAttemptRepository.findById(attemptId)).thenReturn(Optional.of(expiredAttempt));
        when(quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId)).thenReturn(List.of(qq1, qq2));
        when(studentAnswerRepository.findByAttemptId(attemptId)).thenReturn(List.of(savedQ1));
        when(quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quizId, studentId))
                .thenReturn(List.of(expiredAttempt));

        QuizTimeoutSweeper sweeper = new QuizTimeoutSweeper(
                quizAttemptRepository,
                quizQuestionRepository,
                studentAnswerRepository,
                outboxEventRepository,
                eventFactory,
                objectMapper,
                TransactionOperations.withoutTransaction()
        );

        sweeper.sweepExpiredAttempts();

        assertThat(expiredAttempt.getStatus()).isEqualTo(AttemptStatus.TIMED_OUT);
        assertThat(expiredAttempt.getSubmittedAt()).isEqualTo(expiredAt);
        assertThat(expiredAttempt.getScorePercent()).isEqualByComparingTo("50.00");
        assertThat(expiredAttempt.getPassed()).isTrue();

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());

        OutboxEvent savedOutbox = outboxCaptor.getValue();
        assertThat(savedOutbox.getEventType()).isEqualTo("QUIZ_SUBMITTED");
        assertThat(savedOutbox.getStatus()).isEqualTo(OutboxStatus.PENDING);

        JsonNode root = objectMapper.readTree(savedOutbox.getPayload());
        assertThat(root.get("eventId").asText()).isNotBlank();
        assertThat(root.get("eventType").asText()).isEqualTo("QUIZ_SUBMITTED");
        assertThat(root.get("occurredAt").asText()).isNotBlank();
        assertThat(root.get("producer").asText()).isEqualTo("assessment-service");
        assertThat(root.get("version").asText()).isEqualTo("1.0");
        assertThat(root.get("correlationId").asText()).isNotBlank();
        JsonNode payload = root.get("payload");
        assertThat(payload.get("attemptId").asText()).isEqualTo(attemptId.toString());
        assertThat(payload.get("quizId").asText()).isEqualTo(quizId.toString());
        assertThat(payload.get("courseId").asText()).isEqualTo(courseId.toString());
        assertThat(payload.get("studentId").asText()).isEqualTo(studentId.toString());
        assertThat(payload.get("passed").asBoolean()).isTrue();
        assertThat(payload.get("isAutoSubmitted").asBoolean()).isTrue();
        assertThat(payload.get("isBestScoreUpdated").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("P1-6: OutboxPoller publish lên lms.events với routing key chính xác assessment.quiz.submitted và cập nhật PENDING -> SENT")
    void outboxPoller_PublishesToLmsEventsWithExactRoutingKeyAndMarksSent() {
        RecordingRabbitTemplate rabbitTemplate = new RecordingRabbitTemplate();
        OutboxPoller poller = new OutboxPoller(outboxEventRepository, rabbitTemplate);

        OutboxEvent pending = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("QUIZ_ATTEMPT")
                .aggregateId(UUID.randomUUID())
                .eventType("QUIZ_SUBMITTED")
                .payload("{\"eventType\":\"QUIZ_SUBMITTED\",\"producer\":\"assessment-service\"}")
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .build();

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(pending));

        poller.pollAndPublishPendingEvents();

        assertThat(rabbitTemplate.lastExchange).isEqualTo(RabbitMqConfig.LMS_EVENTS_EXCHANGE);
        assertThat(rabbitTemplate.lastRoutingKey).isEqualTo("assessment.quiz.submitted");
        assertThat(new String(rabbitTemplate.lastMessage.getBody(), StandardCharsets.UTF_8))
                .contains("QUIZ_SUBMITTED");
        assertThat(pending.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(pending.getProcessedAt()).isNotNull();
        verify(outboxEventRepository).save(pending);
    }

    @Test
    @DisplayName("P1-7: EnrollmentGuardClient áp dụng Fail-Closed trả 503 ENROLLMENT_SERVICE_UNAVAILABLE khi CircuitBreaker OPEN hoặc lỗi mạng")
    void enrollmentGuardClient_FailClosedOnCircuitBreakerOpenAndTimeout() {
        EnrollmentGuardClient guardClient = new EnrollmentGuardClient(enrollmentClient);
        UUID studentId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();

        // 1. Khi mạch Resilience4j OPEN (CallNotPermittedException)
        CircuitBreaker cb = CircuitBreaker.ofDefaults(EnrollmentGuardClient.CIRCUIT_BREAKER_NAME);
        CallNotPermittedException openEx = CallNotPermittedException.createCallNotPermittedException(cb);

        assertThatThrownBy(() -> guardClient.checkEnrollmentFallback(studentId, courseId, quizId, openEx))
                .isInstanceOf(AssessmentException.class)
                .satisfies(ex -> {
                    AssessmentException ae = (AssessmentException) ex;
                    assertThat(ae.getErrorCode()).isEqualTo(AssessmentErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE.name());
                    assertThat(ae.getHttpStatus().value()).isEqualTo(503);
                });

        // 2. Khi Feign timeout / lỗi kết nối
        assertThatThrownBy(() -> guardClient.checkEnrollmentFallback(studentId, courseId, quizId, new RuntimeException("Read timed out")))
                .isInstanceOf(AssessmentException.class)
                .satisfies(ex -> {
                    AssessmentException ae = (AssessmentException) ex;
                    assertThat(ae.getErrorCode()).isEqualTo(AssessmentErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE.name());
                    assertThat(ae.getHttpStatus().value()).isEqualTo(503);
                });

        // 3. Khi Enrollment Service phản hồi body null -> Fail-Closed 503
        when(enrollmentClient.checkEnrollment(studentId, courseId, quizId))
                .thenReturn(ResponseEntity.ok(null));
        assertThatThrownBy(() -> guardClient.checkEnrollmentWithResilience(studentId, courseId, quizId))
                .isInstanceOf(AssessmentException.class)
                .satisfies(ex -> assertThat(((AssessmentException) ex).getErrorCode())
                        .isEqualTo(AssessmentErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE.name()));
    }
}
