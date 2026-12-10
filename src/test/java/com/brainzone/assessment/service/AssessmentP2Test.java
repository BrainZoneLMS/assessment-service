package com.brainzone.assessment.service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import com.brainzone.assessment.client.EnrollmentGuardClient;
import com.brainzone.assessment.dto.request.SubmitQuizRequest;
import com.brainzone.assessment.event.QuizSubmittedEventFactory;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.OutboxEventRepository;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.repository.QuizAttemptRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.QuizRepository;
import com.brainzone.assessment.repository.StudentAnswerRepository;
import com.brainzone.assessment.service.impl.AttemptTimeoutPersister;
import com.brainzone.assessment.service.impl.QuizServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentP2Test {

    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private QuizRepository quizRepository;
    @Mock
    private QuizQuestionRepository quizQuestionRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private QuizAttemptRepository quizAttemptRepository;
    @Mock
    private StudentAnswerRepository studentAnswerRepository;
    @Mock
    private OutboxEventRepository outboxEventRepository;

    static class StubStringRedisTemplate extends StringRedisTemplate {
        private final ValueOperations<String, String> valueOps;
        boolean releaseExecuted;
        String releasedKey;
        String releasedToken;

        StubStringRedisTemplate(ValueOperations<String, String> valueOps) {
            this.valueOps = valueOps;
        }

        @Override
        public ValueOperations<String, String> opsForValue() {
            return valueOps;
        }

        @Override
        public <T> T execute(RedisScript<T> script, List<String> keys, Object... args) {
            this.releaseExecuted = true;
            this.releasedKey = keys.isEmpty() ? null : keys.get(0);
            this.releasedToken = args.length > 0 ? String.valueOf(args[0]) : null;
            @SuppressWarnings("unchecked")
            T result = (T) Long.valueOf(1L);
            return result;
        }
    }

    @Test
    @DisplayName("P2-8: Chiếm và giải phóng khóa Redis nguyên tử với đúng format key assessment:lock:start & submit")
    void distributedLock_AcquireAndReleaseAtomically() {
        UUID studentId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();

        String startKey = AssessmentDistributedLockService.startLockKey(studentId, quizId);
        String submitKey = AssessmentDistributedLockService.submitLockKey(attemptId);
        assertThat(startKey).isEqualTo("assessment:lock:start:" + studentId + ":" + quizId);
        assertThat(submitKey).isEqualTo("assessment:lock:submit:" + attemptId);

        StubStringRedisTemplate redisTemplate = new StubStringRedisTemplate(valueOperations);
        when(valueOperations.setIfAbsent(eq(startKey), anyString(), eq(AssessmentDistributedLockService.START_LOCK_TTL)))
                .thenReturn(Boolean.TRUE);

        AssessmentDistributedLockService lockService = new AssessmentDistributedLockService(redisTemplate);
        AssessmentDistributedLockService.LockHandle handle = lockService.tryAcquire(startKey, AssessmentDistributedLockService.START_LOCK_TTL);

        assertThat(handle.canProceed()).isTrue();
        assertThat(handle.acquired()).isTrue();

        lockService.release(handle);
        assertThat(redisTemplate.releaseExecuted).isTrue();
        assertThat(redisTemplate.releasedKey).isEqualTo(startKey);
        assertThat(redisTemplate.releasedToken).isEqualTo(handle.token());
    }

    @Test
    @DisplayName("P2-8: Redis sập -> Fail-Open nhường về PostgreSQL Partial Unique Index uq_quiz_attempts_active_student")
    void distributedLock_WhenRedisDown_FailsOpen() {
        String key = AssessmentDistributedLockService.startLockKey(UUID.randomUUID(), UUID.randomUUID());
        StubStringRedisTemplate redisTemplate = new StubStringRedisTemplate(valueOperations);
        when(valueOperations.setIfAbsent(eq(key), anyString(), any(Duration.class)))
                .thenThrow(new RedisConnectionFailureException("Unable to connect to Redis"));

        AssessmentDistributedLockService lockService = new AssessmentDistributedLockService(redisTemplate);
        AssessmentDistributedLockService.LockHandle handle = lockService.tryAcquire(key, AssessmentDistributedLockService.START_LOCK_TTL);

        assertThat(handle.canProceed()).isTrue();
        assertThat(handle.acquired()).isFalse();
    }

    @Test
    @DisplayName("P2-8: Xung đột khóa Redis khi double-click startQuiz/submitQuiz trả 409 Conflict")
    void quizService_WhenLockContended_Throws409Conflict() {
        UUID studentId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();

        StubStringRedisTemplate redisTemplate = new StubStringRedisTemplate(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(Boolean.FALSE);

        AssessmentDistributedLockService lockService = new AssessmentDistributedLockService(redisTemplate);
        ObjectMapper objectMapper = new ObjectMapper();
        QuizServiceImpl quizService = new QuizServiceImpl(
                quizRepository,
                quizQuestionRepository,
                questionRepository,
                quizAttemptRepository,
                new EnrollmentGuardClient(null),
                objectMapper,
                studentAnswerRepository,
                outboxEventRepository,
                new AttemptTimeoutPersister(quizAttemptRepository),
                new QuizSubmittedEventFactory(objectMapper),
                lockService
        );

        assertThatThrownBy(() -> quizService.startQuiz(studentId, quizId))
                .isInstanceOf(AssessmentException.class)
                .satisfies(ex -> assertThat(((AssessmentException) ex).getErrorCode())
                        .isEqualTo(AssessmentErrorCode.ACTIVE_ATTEMPT_EXISTS.name()));

        SubmitQuizRequest submitReq = new SubmitQuizRequest();
        submitReq.setAnswers(List.of());
        assertThatThrownBy(() -> quizService.submitQuiz(studentId, attemptId, submitReq))
                .isInstanceOf(AssessmentException.class)
                .satisfies(ex -> assertThat(((AssessmentException) ex).getErrorCode())
                        .isEqualTo(AssessmentErrorCode.ATTEMPT_ALREADY_SUBMITTED.name()));
    }
}
