package com.brainzone.assessment.service.impl;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.brainzone.assessment.client.EnrollmentClient;
import com.brainzone.assessment.client.EnrollmentGuardClient;
import com.brainzone.assessment.event.QuizSubmittedEventFactory;
import com.brainzone.assessment.dto.request.SubmitQuizRequest;
import com.brainzone.assessment.dto.response.EnrollmentCheckResponse;
import com.brainzone.assessment.dto.response.ExamAnswerResponse;
import com.brainzone.assessment.dto.response.ExamQuestionResponse;
import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.enums.AttemptStatus;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.enums.QuizStatus;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.OutboxEventRepository;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.repository.QuizAttemptRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.QuizRepository;
import com.brainzone.assessment.repository.StudentAnswerRepository;
import com.brainzone.assessment.service.AssessmentDistributedLockService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuizServiceP0Test {

    @Mock
    private QuizRepository quizRepository;
    @Mock
    private QuizQuestionRepository quizQuestionRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private QuizAttemptRepository quizAttemptRepository;
    @Mock
    private EnrollmentClient enrollmentClient;
    @Mock
    private StudentAnswerRepository studentAnswerRepository;
    @Mock
    private OutboxEventRepository outboxEventRepository;

    private ObjectMapper objectMapper;
    private AttemptTimeoutPersister attemptTimeoutPersister;
    private EnrollmentGuardClient enrollmentGuardClient;
    private QuizSubmittedEventFactory quizSubmittedEventFactory;
    private QuizServiceImpl quizService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        attemptTimeoutPersister = new AttemptTimeoutPersister(quizAttemptRepository);
        enrollmentGuardClient = new EnrollmentGuardClient(enrollmentClient);
        quizSubmittedEventFactory = new QuizSubmittedEventFactory(objectMapper);
        quizService = new QuizServiceImpl(
                quizRepository,
                quizQuestionRepository,
                questionRepository,
                quizAttemptRepository,
                enrollmentGuardClient,
                objectMapper,
                studentAnswerRepository,
                outboxEventRepository,
                attemptTimeoutPersister,
                quizSubmittedEventFactory,
                new AssessmentDistributedLockService((StringRedisTemplate) null)
        );
    }

    private QuizQuestion buildQuizQuestion(Quiz quiz, int order, String text) {
        UUID qId = UUID.randomUUID();
        Question q = Question.builder()
                .id(qId)
                .questionText(text)
                .questionType(QuestionType.SINGLE_CHOICE)
                .defaultPoints(BigDecimal.ONE)
                .answers(List.of(
                        Answer.builder().id(UUID.randomUUID()).answerText("A").isCorrect(true).displayOrder(1).build(),
                        Answer.builder().id(UUID.randomUUID()).answerText("B").isCorrect(false).displayOrder(2).build(),
                        Answer.builder().id(UUID.randomUUID()).answerText("C").isCorrect(false).displayOrder(3).build(),
                        Answer.builder().id(UUID.randomUUID()).answerText("D").isCorrect(false).displayOrder(4).build()
                ))
                .build();
        return QuizQuestion.builder()
                .id(UUID.randomUUID())
                .quiz(quiz)
                .question(q)
                .questionOrder(order)
                .points(BigDecimal.ONE)
                .build();
    }

    @Test
    @DisplayName("P0-1 (BR-QUIZ-04): F5 tải lại phiên IN_PROGRESS giữ nguyên 100% thứ tự câu hỏi và thứ tự đáp án từ snapshot")
    void startQuiz_WhenResumingInProgress_DoesNotReshuffleQuestionsOrAnswers() throws Exception {
        UUID studentId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();

        Quiz quiz = Quiz.builder()
                .id(quizId)
                .courseId(courseId)
                .title("Midterm Quiz")
                .durationMinutes(15)
                .passingScorePercent(new BigDecimal("70.00"))
                .maxRetakes(3)
                .status(QuizStatus.PUBLISHED)
                .build();

        QuizQuestion qq1 = buildQuizQuestion(quiz, 1, "Q1");
        QuizQuestion qq2 = buildQuizQuestion(quiz, 2, "Q2");
        QuizQuestion qq3 = buildQuizQuestion(quiz, 3, "Q3");
        List<QuizQuestion> dbQuestions = List.of(qq1, qq2, qq3);

        // Snapshot cố định thứ tự Q3 -> Q1 -> Q2
        List<String> savedOrder = List.of(
                qq3.getQuestion().getId().toString(),
                qq1.getQuestion().getId().toString(),
                qq2.getQuestion().getId().toString()
        );
        String shuffledJson = objectMapper.writeValueAsString(savedOrder);

        QuizAttempt activeAttempt = QuizAttempt.builder()
                .id(attemptId)
                .quiz(quiz)
                .studentId(studentId)
                .attemptNumber(1)
                .status(AttemptStatus.IN_PROGRESS)
                .shuffledQuestionIds(shuffledJson)
                .startedAt(Instant.now().minusSeconds(60))
                .expiresAt(Instant.now().plus(Duration.ofMinutes(14)))
                .build();

        when(quizRepository.findById(quizId)).thenReturn(Optional.of(quiz));
        when(enrollmentClient.checkEnrollment(studentId, courseId, quizId))
                .thenReturn(ResponseEntity.ok(new EnrollmentCheckResponse(true, "ACTIVE", BigDecimal.TEN, true, null, Instant.now())));
        when(quizAttemptRepository.findFirstByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.IN_PROGRESS))
                .thenReturn(Optional.of(activeAttempt));
        when(quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId)).thenReturn(dbQuestions);

        StartQuizResponse firstLoad = quizService.startQuiz(studentId, quizId);
        StartQuizResponse secondLoadAfterF5 = quizService.startQuiz(studentId, quizId);

        List<UUID> expectedQuestionOrder = List.of(
                qq3.getQuestion().getId(),
                qq1.getQuestion().getId(),
                qq2.getQuestion().getId()
        );
        assertThat(firstLoad.getQuestions().stream().map(ExamQuestionResponse::getQuestionId).toList())
                .isEqualTo(expectedQuestionOrder);
        assertThat(secondLoadAfterF5.getQuestions().stream().map(ExamQuestionResponse::getQuestionId).toList())
                .isEqualTo(expectedQuestionOrder);

        // Thứ tự đáp án của từng câu hỏi cũng phải y hệt nhau giữa 2 lần F5
        for (int i = 0; i < expectedQuestionOrder.size(); i++) {
            List<UUID> ans1 = firstLoad.getQuestions().get(i).getAnswers().stream()
                    .map(ExamAnswerResponse::getAnswerId).toList();
            List<UUID> ans2 = secondLoadAfterF5.getQuestions().get(i).getAnswers().stream()
                    .map(ExamAnswerResponse::getAnswerId).toList();
            assertThat(ans1).isEqualTo(ans2);
        }
    }

    @Test
    @DisplayName("P0-2: Nộp bài quá giờ (expires_at + 15s) commit TIMED_OUT trong REQUIRES_NEW trước khi ném 422 ATTEMPT_EXPIRED")
    void submitQuiz_WhenPastGracePeriod_CommitsTimedOutBeforeThrowingExpired() {
        UUID studentId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        Instant expiredAt = Instant.now().minusSeconds(30);

        QuizAttempt attempt = QuizAttempt.builder()
                .id(attemptId)
                .studentId(studentId)
                .status(AttemptStatus.IN_PROGRESS)
                .expiresAt(expiredAt)
                .build();

        when(quizAttemptRepository.findById(attemptId)).thenReturn(Optional.of(attempt));

        SubmitQuizRequest request = new SubmitQuizRequest();
        request.setAnswers(List.of());

        assertThatThrownBy(() -> quizService.submitQuiz(studentId, attemptId, request))
                .isInstanceOf(AssessmentException.class)
                .satisfies(ex -> assertThat(((AssessmentException) ex).getErrorCode())
                        .isEqualTo(AssessmentErrorCode.ATTEMPT_EXPIRED.name()));

        assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.TIMED_OUT);
        assertThat(attempt.getSubmittedAt()).isEqualTo(expiredAt);
        verify(quizAttemptRepository).saveAndFlush(attempt);
    }

    @Test
    @DisplayName("P0-3 (BR-QUIZ-03): maxRetakes == 0 nghĩa là không giới hạn — KHÔNG chặn lượt thi đầu tiên hay lượt thi lại")
    void maxRetakesZero_AllowsUnlimitedAttemptsAndOverviewCanStart() {
        UUID studentId = UUID.randomUUID();
        UUID quizId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();

        Quiz quiz = Quiz.builder()
                .id(quizId)
                .courseId(courseId)
                .title("Practice Quiz")
                .durationMinutes(10)
                .passingScorePercent(new BigDecimal("70.00"))
                .maxRetakes(0)
                .status(QuizStatus.PUBLISHED)
                .build();

        QuizQuestion qq1 = buildQuizQuestion(quiz, 1, "Q1");

        when(quizRepository.findById(quizId)).thenReturn(Optional.of(quiz));
        when(quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId)).thenReturn(List.of(qq1));
        when(quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quizId, studentId))
                .thenReturn(List.of());

        QuizOverviewResponse overview = quizService.getQuizOverview(studentId, quizId);
        assertThat(overview.getCanStart()).isTrue();
        assertThat(overview.getRemainingRetakes()).isNull();

        when(enrollmentClient.checkEnrollment(studentId, courseId, quizId))
                .thenReturn(ResponseEntity.ok(new EnrollmentCheckResponse(true, "ACTIVE", BigDecimal.TEN, true, null, Instant.now())));
        when(quizAttemptRepository.findFirstByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.IN_PROGRESS))
                .thenReturn(Optional.empty());
        when(quizAttemptRepository.countByQuizIdAndStudentIdAndStatusNot(quizId, studentId, AttemptStatus.IN_PROGRESS))
                .thenReturn(5L); // Đã thi 5 lần vẫn được thi tiếp vì maxRetakes = 0
        when(quizAttemptRepository.saveAndFlush(any(QuizAttempt.class))).thenAnswer(inv -> {
            QuizAttempt a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        StartQuizResponse startResponse = quizService.startQuiz(studentId, quizId);
        assertThat(startResponse.getAttemptNumber()).isEqualTo(6);
        assertThat(startResponse.getTotalQuestions()).isEqualTo(1);
    }
}
