package com.brainzone.assessment.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.LinkedHashMap;

import com.fasterxml.jackson.core.type.TypeReference;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.brainzone.assessment.client.EnrollmentGuardClient;
import com.brainzone.assessment.event.QuizSubmittedEventFactory;
import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.request.QuestionAssignmentRequest;
import com.brainzone.assessment.dto.request.SubmitAnswerItemRequest;
import com.brainzone.assessment.dto.request.SubmitQuizRequest;
import com.brainzone.assessment.dto.request.AutoSubmitQuizRequest;
import com.brainzone.assessment.dto.request.UpdateQuizRequest;
import com.brainzone.assessment.dto.response.ExamAnswerResponse;
import com.brainzone.assessment.dto.response.ExamQuestionResponse;
import com.brainzone.assessment.dto.response.PaginationMetadata;
import com.brainzone.assessment.dto.response.PublishQuizResponse;
import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.dto.response.QuestionReviewDetailResponse;
import com.brainzone.assessment.dto.response.QuizAttemptsHistoryData;
import com.brainzone.assessment.dto.response.QuizAttemptsHistoryResponse;
import com.brainzone.assessment.dto.response.SubmitQuizResponse;
import com.brainzone.assessment.dto.response.AttemptHistoryItemResponse;
import com.brainzone.assessment.dto.response.AutoSubmitQuizResponse;
import com.brainzone.assessment.dto.response.AttemptDetailResponse;
import com.brainzone.assessment.dto.response.QuizSummaryResponse;
import com.brainzone.assessment.dto.response.HardestQuestionMetric;
import com.brainzone.assessment.dto.response.CourseAssessmentMetricsResponse;
import com.brainzone.assessment.dto.response.ChapterQuizzesResponse;
import com.brainzone.assessment.dto.response.InstructorQuizDetailResponse;
import com.brainzone.assessment.dto.response.InstructorQuizQuestionItemResponse;
import com.brainzone.assessment.dto.response.AnswerResponse;
import com.brainzone.assessment.dto.response.QuizAnalyticsResponse;
import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.entity.StudentAnswer;
import com.brainzone.assessment.entity.OutboxEvent;
import com.brainzone.assessment.enums.OutboxStatus;
import com.brainzone.assessment.enums.QuizStatus;
import com.brainzone.assessment.enums.AttemptStatus;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.QuizRepository;
import com.brainzone.assessment.repository.QuizAttemptRepository;
import com.brainzone.assessment.repository.StudentAnswerRepository;
import com.brainzone.assessment.repository.OutboxEventRepository;
import com.brainzone.assessment.service.AssessmentDistributedLockService;
import com.brainzone.assessment.service.QuizService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuizServiceImpl implements QuizService {
    private final QuizRepository quizRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final EnrollmentGuardClient enrollmentGuardClient;
    private final ObjectMapper objectMapper;
    private final StudentAnswerRepository studentAnswerRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AttemptTimeoutPersister attemptTimeoutPersister;
    private final QuizSubmittedEventFactory quizSubmittedEventFactory;
    private final AssessmentDistributedLockService distributedLockService;

    @Override
    @Transactional
    public QuizResponse createQuiz(UUID instructorId, CreateQuizRequest request) {
        log.info("Creating quiz: instructorId={}, title='{}', courseId={}", instructorId, request.getTitle(), request.getCourseId());

        // 1. Tạo bản ghi Quiz với trạng thái mặc định DRAFT
        Quiz quiz = Quiz.builder()
                .courseId(request.getCourseId())
                .chapterId(request.getChapterId())
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .durationMinutes(request.getDurationMinutes())
                .passingScorePercent(request.getPassingScorePercent())
                .maxRetakes(request.getMaxRetakes())
                .status(QuizStatus.DRAFT)
                .build();
        Quiz savedQuiz = quizRepository.saveAndFlush(quiz);

        // 2. Gán danh sách câu hỏi vào Quiz (nếu có)
        int totalQuestions = 0;
        BigDecimal maxScore = BigDecimal.ZERO;

        if (request.getQuestionAssignments() != null && !request.getQuestionAssignments().isEmpty()) {
            for (QuestionAssignmentRequest assignReq : request.getQuestionAssignments()) {
                Question question = questionRepository.findByIdAndIsDeletedFalse(assignReq.getQuestionId())
                        .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUESTION_NOT_FOUND));

                QuizQuestion quizQuestion = QuizQuestion.builder()
                        .quiz(savedQuiz)
                        .question(question)
                        .questionOrder(assignReq.getQuestionOrder() != null ? assignReq.getQuestionOrder() : (totalQuestions + 1))
                        .points(assignReq.getPoints() != null ? assignReq.getPoints() : question.getDefaultPoints())
                        .build();
                
                quizQuestionRepository.save(quizQuestion);
                totalQuestions++;
                maxScore = maxScore.add(quizQuestion.getPoints());
            }
        }

        return QuizResponse.builder()
                .id(savedQuiz.getId())
                .courseId(savedQuiz.getCourseId())
                .chapterId(savedQuiz.getChapterId())
                .title(savedQuiz.getTitle())
                .description(savedQuiz.getDescription())
                .durationMinutes(savedQuiz.getDurationMinutes())
                .passingScorePercent(savedQuiz.getPassingScorePercent())
                .maxRetakes(savedQuiz.getMaxRetakes())
                .status(savedQuiz.getStatus())
                .totalQuestions(totalQuestions)
                .maxScore(maxScore)
                .createdAt(savedQuiz.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public PublishQuizResponse publishQuiz(UUID instructorId, UUID quizId) {
        log.info("Publishing quiz: instructorId={}, quizId={}", instructorId, quizId);

        // 1. Tìm bài Quiz trong CSDL
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));
        
        // 2. Kiểm tra quyền sở hữu
        // Nếu bài thi đã PUBLISHED rồi thì giữ tính Idempotent
        if (quiz.getStatus() == QuizStatus.PUBLISHED) {
            log.info("Quiz {} is already published.", quizId);
        }

        // 3. Phải có ít nhất 1 câu hỏi và tổng điểm > 0
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId);
        if (quizQuestions == null || quizQuestions.isEmpty()) {
            throw new AssessmentException(
                AssessmentErrorCode.INVALID_QUIZ_CONFIGURATION,
                "Bài kiểm tra phải có tối thiểu 01 câu hỏi trước khi xuất bản."
            );
        }

        BigDecimal maxScore = quizQuestions.stream()
                .map(QuizQuestion::getPoints)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (maxScore.compareTo(BigDecimal.ZERO) <= 0) {
            throw new AssessmentException(
                AssessmentErrorCode.INVALID_QUIZ_CONFIGURATION,
                "Tổng điểm bài kiểm tra phải lớn hơn 0 trước khi xuất bản."
            );
        }

        // 4. Cập nhật trạng thái PUBLISHED và kích hoạt đóng băng đề thi
        quiz.setStatus(QuizStatus.PUBLISHED);
        quizRepository.save(quiz);

        return PublishQuizResponse.builder()
                .quizId(quiz.getId())
                .title(quiz.getTitle())
                .status(quiz.getStatus())
                .totalQuestions(quizQuestions.size())
                .maxScore(maxScore)
                .publishedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public QuizOverviewResponse getQuizOverview(UUID studentId, UUID quizId) {
        log.info("Fetching quiz overview: studentId={}, quizId={}", studentId, quizId);

        // 1. Tìm thông tin bài Quiz
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Lấy cấu trúc câu hỏi và tính tổng điểm tối đa
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId);
        int totalQuestions = quizQuestions.size();
        BigDecimal maxScore = quizQuestions.stream()
                .map(q -> q.getPoints() != null ? q.getPoints() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 3. Lấy lịch sử các lần thi của học viên
        List<QuizAttempt> attempts = quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quizId, studentId);

        // Đếm các lần thi đã nộp/kết thúc
        int attemptsUsed = (int) attempts.stream()
                .filter(a -> a.getStatus() != AttemptStatus.IN_PROGRESS)
                .count();

        // Kiểm tra xem có phiên thi nào đang làm dở không
        Optional<QuizAttempt> activeAttemptOpt = attempts.stream()
                .filter(a -> a.getStatus() == AttemptStatus.IN_PROGRESS)
                .findFirst();
        UUID activeAttemptId = activeAttemptOpt.map(QuizAttempt::getId).orElse(null);

        // Tính điểm cao nhất
        BigDecimal bestScore = attempts.stream()
                .filter(a -> a.getStatus() != AttemptStatus.IN_PROGRESS)
                .map(QuizAttempt::getScorePercent)
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        
        // Kiểm tra học viên đã vượt qua bài quiz chưa
        boolean hasPassed = attempts.stream()
            .anyMatch(a -> Boolean.TRUE.equals(a.getPassed())
            || (a.getScorePercent() != null && a.getScorePercent().compareTo(quiz.getPassingScorePercent()) >= 0));

        Integer remainingRetakes = calculateRemainingRetakes(quiz.getMaxRetakes(), attemptsUsed);
        boolean hasRemainingAttempts = remainingRetakes == null || remainingRetakes > 0;

        // Điều kiện được bấm bắt đầu: Bài thi phải PUBLISHED VÀ (đang có bài thi dở HOẶC không giới hạn / còn lượt làm bài)
        boolean canStart = quiz.getStatus() == QuizStatus.PUBLISHED
                && (activeAttemptOpt.isPresent() || hasRemainingAttempts);

        return QuizOverviewResponse.builder()
                .quizId(quiz.getId())
                .title(quiz.getTitle())
                .description(quiz.getDescription())
                .durationMinutes(quiz.getDurationMinutes())
                .passingScorePercent(quiz.getPassingScorePercent())
                .totalQuestions(totalQuestions)
                .maxScore(maxScore)
                .maxRetakes(quiz.getMaxRetakes())
                .attemptsUsed(attemptsUsed)
                .remainingRetakes(remainingRetakes)
                .bestScore(bestScore)
                .hasPassed(hasPassed)
                .canStart(canStart)
                .activeAttemptId(activeAttemptId)
                .build();
    }

    @Override
    @Transactional
    public StartQuizResponse startQuiz(UUID studentId, UUID quizId) {
        log.info("Starting quiz attempt: studentId={}, quizId={}", studentId, quizId);

        String lockKey = AssessmentDistributedLockService.startLockKey(studentId, quizId);
        AssessmentDistributedLockService.LockHandle lock = distributedLockService.tryAcquire(
                lockKey, AssessmentDistributedLockService.START_LOCK_TTL);
        if (!lock.canProceed()) {
            throw new AssessmentException(AssessmentErrorCode.ACTIVE_ATTEMPT_EXISTS);
        }

        try {
            return doStartQuiz(studentId, quizId);
        } finally {
            distributedLockService.release(lock);
        }
    }

    private StartQuizResponse doStartQuiz(UUID studentId, UUID quizId) {

        // 1. Tìm thông tin bài Quiz
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Thẩm định trạng thái: Phải PUBLISHED mới được thi
        if (quiz.getStatus() != QuizStatus.PUBLISHED) {
            log.warn("Quiz {} is not published (status={})", quizId, quiz.getStatus());
            throw new AssessmentException(AssessmentErrorCode.QUIZ_NOT_PUBLISHED);
        }

        // 3. GỌI OPENFEIGN SANG ENROLLMENT SERVICE (API 10) KIỂM TRA ĐIỀU KIỆN TIÊN QUYẾT
        validateEnrollmentPrerequisites(studentId, quiz.getCourseId(), quiz.getId());

        // 4. Khôi phục phiên thi đang làm dở nếu chưa hết giờ
        Optional<QuizAttempt> activeAttemptOpt = quizAttemptRepository.findFirstByQuizIdAndStudentIdAndStatus(
                quizId, studentId, AttemptStatus.IN_PROGRESS
        );

        if (activeAttemptOpt.isPresent()) {
            QuizAttempt activeAttempt = activeAttemptOpt.get();
            Instant now = Instant.now();

            // Nếu còn trong thời gian làm bài (kể cả 15s grace period) -> Khôi phục phiên cũ
            if (now.isBefore(activeAttempt.getExpiresAt().plusSeconds(15))) {
                log.info("Active attempt {} found in progress. Recovering session...", activeAttempt.getId());
                long remainingSeconds = Math.max(0, Duration.between(now, activeAttempt.getExpiresAt()).getSeconds());
                return buildExamResponse(activeAttempt, quiz, remainingSeconds);
            } else {
                // Đã quá giờ -> Đóng phiên cũ thành TIMED_OUT
                log.warn("Active attempt {} has expired. Marking as TIMED_OUT.", activeAttempt.getId());
                activeAttempt.setStatus(AttemptStatus.TIMED_OUT);
                quizAttemptRepository.save(activeAttempt);
            }
        }

        // 5. Kiểm tra giới hạn số lượt thi lại (BR-QUIZ-03: maxRetakes == 0 nghĩa là không giới hạn)
        long finishedAttempts = quizAttemptRepository.countByQuizIdAndStudentIdAndStatusNot(
            quizId, studentId, AttemptStatus.IN_PROGRESS
        );

        int maxRetakes = quiz.getMaxRetakes() != null ? quiz.getMaxRetakes() : 0;
        if (maxRetakes > 0 && finishedAttempts >= maxRetakes) {
            log.warn("Student {} reached max retakes ({}/{}) for quiz {}", studentId, finishedAttempts, maxRetakes, quizId);
            throw new AssessmentException(AssessmentErrorCode.MAX_RETAKES_REACHED);
        }

        // 6. THUẬT TOÁN XÁO TRỘN FISHER-YATES
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId);
        if (quizQuestions.isEmpty()) {
            throw new AssessmentException(AssessmentErrorCode.INVALID_QUIZ_CONFIGURATION, "Bài thi chưa có câu hỏi.");
        }

        List<QuizQuestion> shuffledQuestions = new ArrayList<>(quizQuestions);
        Collections.shuffle(shuffledQuestions); // Xáo trộn ngẫu nhiên thứ tự câu hỏi

        // Lưu danh sách ID các câu hỏi đã xáo trộn dưới dạng JSON để bảo toàn đề thi phiên này
        List<String> shuffledQuestionIds = shuffledQuestions.stream()
                .map(qq -> qq.getQuestion().getId().toString())
                .toList();

        String shuffledJson;
        try {
            shuffledJson = objectMapper.writeValueAsString(shuffledQuestionIds);
        } catch (Exception e) {
            shuffledJson = "[]";
        }

        // 7. THIẾT LẬP ĐỒNG HỒ MÁY CHỦ
        Instant startedAt = Instant.now();
        Instant expiresAt = startedAt.
        plus(Duration.ofMinutes(quiz.getDurationMinutes()));
        int attemptNumber = (int) finishedAttempts + 1;

        QuizAttempt newAttempt = QuizAttempt.builder()
            .quiz(quiz)
            .studentId(studentId)
            .attemptNumber(attemptNumber)
            .status(AttemptStatus.IN_PROGRESS)
            .shuffledQuestionIds(shuffledJson)
            .startedAt(startedAt)
            .expiresAt(expiresAt)
            .build();

        QuizAttempt savedAttempt = quizAttemptRepository.saveAndFlush(newAttempt);
        long remainingSeconds = Duration.between(startedAt, expiresAt).getSeconds();

        return buildExamResponse(savedAttempt, quiz, remainingSeconds);
    }

    /**
     * Gọi OpenFeign sang Enrollment Service qua Resilience4j CircuitBreaker + Retry (Fail-Closed)
     */
    private void validateEnrollmentPrerequisites(UUID studentId, UUID courseId, UUID quizId) {
        var check = enrollmentGuardClient.checkEnrollmentWithResilience(studentId, courseId, quizId);

        if (check == null || !Boolean.TRUE.equals(check.isEnrolled())) {
            log.warn("Student {} is NOT enrolled in course {}", studentId, courseId);
            throw new AssessmentException(AssessmentErrorCode.NOT_ENROLLED);
        }

        if (!Boolean.TRUE.equals(check.isUnlocked())) {
            log.warn("Quiz {} is LOCKED for student {}. Reason: {}", quizId, studentId, check.lockedReason());
            throw new AssessmentException(AssessmentErrorCode.QUIZ_LOCKED);
        }
    }

    /**
     * Đóng gói đề thi trả về học viên (BR-QUIZ-04):
     * Giữ nguyên thứ tự câu hỏi đã lưu trong attempt.getShuffledQuestionIds() và xáo trộn phương án
     * theo seed cố định (attemptId, questionId) để F5 hoặc đổi thiết bị KHÔNG bị đảo lại đề.
     */
    private StartQuizResponse buildExamResponse(QuizAttempt attempt, Quiz quiz, long remainingSeconds) {
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());
        List<QuizQuestion> questionsToRender = resolveOrderedQuestions(attempt, quizQuestions);

        List<ExamQuestionResponse> renderedQuestions = new ArrayList<>();
        int qOrder = 1;

        for (QuizQuestion qq : questionsToRender) {
            Question q = qq.getQuestion();
            List<Answer> answers = new ArrayList<>(q.getAnswers());
            answers.sort(Comparator.comparing(
                    Answer::getDisplayOrder,
                    Comparator.nullsLast(Comparator.naturalOrder())
            ).thenComparing(Answer::getId, Comparator.nullsLast(Comparator.naturalOrder())));

            // Xáo trộn phương án cố định theo phiên thi (attemptId + questionId) để chống lộ đề và bất biến khi F5
            Collections.shuffle(answers, buildDeterministicRandom(attempt.getId(), q.getId()));

            List<ExamAnswerResponse> renderedAnswers = new ArrayList<>();
            int aOrder = 1;
            for (Answer a : answers) {
                renderedAnswers.add(ExamAnswerResponse.builder()
                    .answerId(a.getId())
                    .answerText(a.getAnswerText())
                    .displayOrder(aOrder++)
                    .build());
            }

            renderedQuestions.add(ExamQuestionResponse.builder()
                .questionId(q.getId())
                .questionText(q.getQuestionText())
                .questionType(q.getQuestionType())
                .points(qq.getPoints())
                .displayOrder(qOrder++)
                .answers(renderedAnswers)
                .build());
        }

        return StartQuizResponse.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .attemptNumber(attempt.getAttemptNumber())
                .durationMinutes(quiz.getDurationMinutes())
                .startedAt(attempt.getStartedAt())
                .expiresAt(attempt.getExpiresAt())
                .remainingSeconds(remainingSeconds)
                .totalQuestions(renderedQuestions.size())
                .questions(renderedQuestions)
                .build();
    }

    private List<QuizQuestion> resolveOrderedQuestions(QuizAttempt attempt, List<QuizQuestion> quizQuestions) {
        String shuffledJson = attempt.getShuffledQuestionIds();
        if (shuffledJson == null || shuffledJson.isBlank()) {
            return new ArrayList<>(quizQuestions);
        }

        try {
            List<String> savedOrder = objectMapper.readValue(shuffledJson, new TypeReference<List<String>>() {});
            if (savedOrder == null || savedOrder.isEmpty()) {
                return new ArrayList<>(quizQuestions);
            }

            Map<UUID, QuizQuestion> byQuestionId = new LinkedHashMap<>();
            for (QuizQuestion qq : quizQuestions) {
                byQuestionId.put(qq.getQuestion().getId(), qq);
            }

            List<QuizQuestion> ordered = new ArrayList<>(quizQuestions.size());
            for (String rawId : savedOrder) {
                try {
                    UUID qId = UUID.fromString(rawId);
                    QuizQuestion matched = byQuestionId.remove(qId);
                    if (matched != null) {
                        ordered.add(matched);
                    }
                } catch (IllegalArgumentException ignored) {
                    log.warn("Invalid question UUID '{}' in shuffled_question_ids for attempt {}", rawId, attempt.getId());
                }
            }
            // Fallback an toàn nếu đề có câu hỏi chưa nằm trong snapshot cũ
            ordered.addAll(byQuestionId.values());
            return ordered;
        } catch (Exception e) {
            log.warn("Failed to parse shuffled_question_ids for attempt {}, falling back to default order: {}",
                    attempt.getId(), e.getMessage());
            return new ArrayList<>(quizQuestions);
        }
    }

    private Random buildDeterministicRandom(UUID attemptId, UUID questionId) {
        long seed = 0L;
        if (attemptId != null) {
            seed ^= attemptId.getMostSignificantBits() ^ attemptId.getLeastSignificantBits();
        }
        if (questionId != null) {
            seed ^= (questionId.getMostSignificantBits() * 31L) ^ questionId.getLeastSignificantBits();
        }
        return new Random(seed);
    }

    private Integer calculateRemainingRetakes(Integer maxRetakes, int attemptsUsed) {
        if (maxRetakes == null || maxRetakes == 0) {
            return null;
        }
        return Math.max(0, maxRetakes - attemptsUsed);
    }

    @Override
    @Transactional
    public SubmitQuizResponse submitQuiz(UUID studentId, UUID attemptId, SubmitQuizRequest request) {
        log.info("Submitting quiz attempt: studentId={}, attemptId={}", studentId, attemptId);

        String lockKey = AssessmentDistributedLockService.submitLockKey(attemptId);
        AssessmentDistributedLockService.LockHandle lock = distributedLockService.tryAcquire(
                lockKey, AssessmentDistributedLockService.SUBMIT_LOCK_TTL);
        if (!lock.canProceed()) {
            throw new AssessmentException(AssessmentErrorCode.ATTEMPT_ALREADY_SUBMITTED);
        }

        try {
            return doSubmitQuiz(studentId, attemptId, request);
        } finally {
            distributedLockService.release(lock);
        }
    }

    private SubmitQuizResponse doSubmitQuiz(UUID studentId, UUID attemptId, SubmitQuizRequest request) {

        // 1. Tìm phiên làm bài thi
        QuizAttempt attempt = quizAttemptRepository.findById(attemptId)
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.ATTEMPT_NOT_FOUND));

        // Kiểm tra quyền sở hữu bài thi
        if (!attempt.getStudentId().equals(studentId)) {
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);
        }

        // 2. Chống nộp đúp
        if (attempt.getStatus() == AttemptStatus.GRADED) {
            log.info("Attempt {} is already GRADED. Returning existing result.", attemptId);
            return buildAlreadyGradedResponse(attempt);
        }

        // 3. Kiểm tra Grace Period 15s (Commit TIMED_OUT bằng REQUIRES_NEW trước khi ném 422 ATTEMPT_EXPIRED để không bị rollback)
        Instant submittedAt = Instant.now();
        if (submittedAt.isAfter(attempt.getExpiresAt().plusSeconds(15))) {
            log.warn("Attempt {} expired! Submitted at {}, expired at +15s {}", attemptId, submittedAt, attempt.getExpiresAt().plusSeconds(15));
            attemptTimeoutPersister.markTimedOutInNewTransaction(attemptId, attempt.getExpiresAt());
            throw new AssessmentException(
                AssessmentErrorCode.ATTEMPT_EXPIRED,
                "Thời gian làm bài đã hết vượt quá Grace Period 15 giây."
            );
        }

        // 4. THUẬT TOÁN CHẤM ĐIỂM TỨC THÌ ALL-OR-NOTHING
        Quiz quiz = attempt.getQuiz();
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());

        // Gom danh sách đáp án học viên chọn theo questionId
        Map<UUID, List<UUID>> studentAnswerMap = request.getAnswers().stream()
                .collect(Collectors.toMap(
                    SubmitAnswerItemRequest::getQuestionId,
                    req -> req.getSelectedAnswerIds() != null ? req.getSelectedAnswerIds() : Collections.emptyList(),
                    (existing, replace) -> existing
                ));

        BigDecimal totalScore = BigDecimal.ZERO;
        BigDecimal maxScore = BigDecimal.ZERO;
        List<QuestionReviewDetailResponse> reviewDetails = new ArrayList<>();

        for (QuizQuestion qq : quizQuestions){
            Question q = qq.getQuestion();
            BigDecimal points = qq.getPoints() != null ? qq.getPoints() : BigDecimal.valueOf(1.00);
            maxScore = maxScore.add(points);

            List<UUID> selectedIds = studentAnswerMap.getOrDefault(q.getId(), Collections.emptyList());
            List<UUID> correctIds = q.getAnswers().stream()
                    .filter(Answer::isCorrect)
                    .map(Answer::getId)
                    .toList();
            
            boolean isCorrect = !correctIds.isEmpty() && new HashSet<>(selectedIds).equals(new HashSet<>(correctIds));

            BigDecimal scoreEarned = isCorrect ? points : BigDecimal.ZERO;
            totalScore = totalScore.add(scoreEarned);

            // Lưu vết câu trả lời của học viên
            String selectedJson = "[]";
            try {
                selectedJson = objectMapper.writeValueAsString(selectedIds);
            } catch (Exception ignored) {}

            StudentAnswer studentAnswer = StudentAnswer.builder()
                .attempt(attempt)
                .question(q)
                .selectedAnswerIds(selectedJson)
                .isCorrect(isCorrect)
                .scoreEarned(scoreEarned)
                .build();
            
            studentAnswerRepository.save(studentAnswer);

            // Đóng gói chi tiết lời giải (sau khi nộp bài mới mở khóa)
            reviewDetails.add(QuestionReviewDetailResponse.builder()
                .questionId(q.getId())
                .questionText(q.getQuestionText())
                .questionType(q.getQuestionType())
                .isCorrect(isCorrect)
                .points(points)
                .scoreEarned(scoreEarned)
                .selectedAnswerIds(selectedIds)
                .correctAnswerIds(correctIds)
                .explanation(q.getExplanation())
                .build());
        }

        // 5. Tính toán tỷ lệ % và kết quả Đạt/Chưa đạt
        BigDecimal scorePercent = maxScore.compareTo(BigDecimal.ZERO) > 0
            ? totalScore.multiply(BigDecimal.valueOf(100)).divide(maxScore, 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        boolean passed = scorePercent.compareTo(quiz.getPassingScorePercent()) >= 0;

        // 6. Bảo toàn Best Score
        BigDecimal previousBest = quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quiz.getId(), studentId)
                    .stream()
                    .filter(a -> a.getStatus() == AttemptStatus.GRADED && !a.getId().equals(attempt.getId()))
                    .map(QuizAttempt::getScorePercent)
                    .filter(Objects::nonNull)
                    .max(BigDecimal::compareTo)
                    .orElse(BigDecimal.ZERO);

        BigDecimal bestScore = previousBest.max(scorePercent);
        boolean isBestScoreUpdated = scorePercent.compareTo(previousBest) > 0;

        // 7. Cập nhật trạng thái bản ghi QuizAttempt
        attempt.setStatus(AttemptStatus.GRADED);
        attempt.setSubmittedAt(submittedAt);
        attempt.setTotalScore(totalScore);
        attempt.setMaxScore(maxScore);
        attempt.setScorePercent(scorePercent);
        attempt.setPassed(passed);
        quizAttemptRepository.saveAndFlush(attempt);

        // 8. GHI BẢN GHI TRANSACTIONAL OUTBOX CHUẨN 7-FIELD DomainEventEnvelope (ADR-001, ADR-002)
        OutboxEvent outboxEvent = quizSubmittedEventFactory.createOutboxEvent(
                attempt,
                quiz,
                scorePercent,
                maxScore,
                passed,
                bestScore,
                isBestScoreUpdated,
                false,
                submittedAt
        );
        outboxEventRepository.save(outboxEvent);

        return SubmitQuizResponse.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .attemptNumber(attempt.getAttemptNumber())
                .status(attempt.getStatus())
                .totalScore(totalScore)
                .maxScore(maxScore)
                .scorePercent(scorePercent)
                .passingScorePercent(quiz.getPassingScorePercent())
                .passed(passed)
                .bestScore(bestScore)
                .isBestScoreUpdated(isBestScoreUpdated)
                .submittedAt(submittedAt)
                .reviewDetails(reviewDetails)
                .build();
    }

    /**
     * Trả về kết quả nếu phiên thi đã được chấm trước đó (Idempotent)
     */
    private SubmitQuizResponse buildAlreadyGradedResponse(QuizAttempt attempt) {
        Quiz quiz = attempt.getQuiz();
        return SubmitQuizResponse.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .attemptNumber(attempt.getAttemptNumber())
                .status(attempt.getStatus())
                .totalScore(attempt.getTotalScore())
                .maxScore(attempt.getMaxScore())
                .scorePercent(attempt.getScorePercent())
                .passingScorePercent(quiz.getPassingScorePercent())
                .passed(attempt.getPassed())
                .bestScore(attempt.getScorePercent())
                .isBestScoreUpdated(false)
                .submittedAt(attempt.getSubmittedAt())
                .reviewDetails(Collections.emptyList())
                .build();
    }

    @Override
    @Transactional
    public AutoSubmitQuizResponse autoSubmitQuiz(UUID studentId, UUID attemptId, AutoSubmitQuizRequest request) {
        log.info("Auto-submitting quiz attempt: studentId={}, attemptId={}", studentId, attemptId);

        String lockKey = AssessmentDistributedLockService.submitLockKey(attemptId);
        AssessmentDistributedLockService.LockHandle lock = distributedLockService.tryAcquire(
                lockKey, AssessmentDistributedLockService.SUBMIT_LOCK_TTL);
        if (!lock.canProceed()) {
            throw new AssessmentException(AssessmentErrorCode.ATTEMPT_ALREADY_SUBMITTED);
        }

        try {
            return doAutoSubmitQuiz(studentId, attemptId, request);
        } finally {
            distributedLockService.release(lock);
        }
    }

    private AutoSubmitQuizResponse doAutoSubmitQuiz(UUID studentId, UUID attemptId, AutoSubmitQuizRequest request) {

        // 1. Tìm phiên làm bài thi
        QuizAttempt attempt = quizAttemptRepository.findById(attemptId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.ATTEMPT_NOT_FOUND));

        if (!attempt.getStudentId().equals(studentId)) {
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);
        }

        // 2. Nếu đã nộp trước đó thì trả về kết quả ngay
        if (attempt.getStatus() == AttemptStatus.TIMED_OUT || attempt.getStatus() == AttemptStatus.GRADED) {
            log.info("Attempt {} is already finalized with status {}. Returning existing result.", attemptId, attempt.getStatus());
            return buildAlreadyFinalizedAutoSubmitResponse(attempt, studentId);
        }

        // 3. THU THẬP VÀ CHẤM ĐIỂM CÁC CÂU ĐÃ KỊP TRẢ LỜI
        Instant submittedAt = Instant.now();
        Quiz quiz = attempt.getQuiz();
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());

        List<SubmitAnswerItemRequest> answers = (request != null && request.getAnswers() != null)
            ? request.getAnswers() : Collections.emptyList();

        Map<UUID, List<UUID>> studentAnswerMap = answers.stream()
                .collect(Collectors.toMap(
                    SubmitAnswerItemRequest::getQuestionId,
                    req -> req.getSelectedAnswerIds() != null ? req.getSelectedAnswerIds() : Collections.emptyList(),
                    (existing, replace) -> existing
                ));
        
        BigDecimal totalScore = BigDecimal.ZERO;
        BigDecimal maxScore = BigDecimal.ZERO;

        for (QuizQuestion qq : quizQuestions) {
            Question q = qq.getQuestion();
            BigDecimal points = qq.getPoints() != null ? qq.getPoints() : BigDecimal.valueOf(1.00);
            maxScore = maxScore.add(points);

            List<UUID> selectedIds = studentAnswerMap.getOrDefault(q.getId(), Collections.emptyList());
            List<UUID> correctIds = q.getAnswers().stream()
                .filter(Answer::isCorrect)
                .map(Answer::getId)
                .toList();

            boolean isCorrect = !selectedIds.isEmpty()
                    && !correctIds.isEmpty() && new HashSet<>(selectedIds).equals(new HashSet<>(correctIds));
            
            BigDecimal scoreEarned = isCorrect ? points : BigDecimal.ZERO;
            totalScore = totalScore.add(scoreEarned);

            String selectedJson = "[]";
            try {
                selectedJson = objectMapper.writeValueAsString(selectedIds);
            } catch (Exception ignored) {}

            StudentAnswer studentAnswer = StudentAnswer.builder()
                .attempt(attempt)
                .question(q)
                .selectedAnswerIds(selectedJson)
                .isCorrect(isCorrect)
                .scoreEarned(scoreEarned)
                .build();
            studentAnswerRepository.save(studentAnswer);
        }

        // 4. Tính điểm phần trăm và kết quả Đạt
        BigDecimal scorePercent = maxScore.compareTo(BigDecimal.ZERO) > 0
            ? totalScore.multiply(BigDecimal.valueOf(100)).divide(maxScore, 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        boolean passed = scorePercent.compareTo(quiz.getPassingScorePercent()) >= 0;

        // 5. Cập nhật Best Score
        BigDecimal previousBest = quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quiz.getId(), studentId)
            .stream()
            .filter(a -> (a.getStatus() == AttemptStatus.GRADED || a.getStatus() == AttemptStatus.TIMED_OUT) && !a.getId().equals(attempt.getId()))
            .map(QuizAttempt::getScorePercent)
            .filter(Objects::nonNull)
            .max(BigDecimal::compareTo)
            .orElse(BigDecimal.ZERO);
        
        BigDecimal bestScore = previousBest.max(scorePercent);
        boolean isBestScoreUpdated = scorePercent.compareTo(previousBest) > 0;

        // 6. Cập nhật trạng thái TIMED_OUT
        attempt.setStatus(AttemptStatus.TIMED_OUT);
        attempt.setSubmittedAt(submittedAt);
        attempt.setTotalScore(totalScore);
        attempt.setMaxScore(maxScore);
        attempt.setScorePercent(scorePercent);
        attempt.setPassed(passed);
        quizAttemptRepository.saveAndFlush(attempt);

        // 7. GHI TRANSACTIONAL OUTBOX CHUẨN 7-FIELD DomainEventEnvelope (ADR-001, ADR-002)
        OutboxEvent outboxEvent = quizSubmittedEventFactory.createOutboxEvent(
                attempt,
                quiz,
                scorePercent,
                maxScore,
                passed,
                bestScore,
                isBestScoreUpdated,
                true,
                submittedAt
        );
        outboxEventRepository.save(outboxEvent);

        return AutoSubmitQuizResponse.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .attemptNumber(attempt.getAttemptNumber())
                .status(attempt.getStatus())
                .totalScore(totalScore)
                .maxScore(maxScore)
                .scorePercent(scorePercent)
                .passingScorePercent(quiz.getPassingScorePercent())
                .passed(passed)
                .bestScore(bestScore)
                .isBestScoreUpdated(isBestScoreUpdated)
                .isAutoSubmitted(true)
                .submittedAt(submittedAt)
                .build();
    }

    private AutoSubmitQuizResponse buildAlreadyFinalizedAutoSubmitResponse(QuizAttempt attempt, UUID studentId) {
        Quiz quiz = attempt.getQuiz();
        BigDecimal bestScore = quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quiz.getId(), studentId)
            .stream()
            .filter(a -> a.getStatus() == AttemptStatus.GRADED || a.getStatus() == AttemptStatus.TIMED_OUT)
            .map(QuizAttempt::getScorePercent)
            .filter(Objects::nonNull)
            .max(BigDecimal::compareTo)
            .orElse(attempt.getScorePercent() != null ? attempt.getScorePercent() : BigDecimal.ZERO);

        return AutoSubmitQuizResponse.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .attemptNumber(attempt.getAttemptNumber())
                .status(attempt.getStatus())
                .totalScore(attempt.getTotalScore())
                .maxScore(attempt.getMaxScore())
                .scorePercent(attempt.getScorePercent())
                .passingScorePercent(quiz.getPassingScorePercent())
                .passed(attempt.getPassed())
                .bestScore(bestScore)
                .isBestScoreUpdated(false)
                .isAutoSubmitted(attempt.getStatus() == AttemptStatus.TIMED_OUT)
                .submittedAt(attempt.getSubmittedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public QuizAttemptsHistoryResponse getQuizAttemptsHistory(UUID studentId, UUID quizId, Pageable pageable) {
        log.info("Fetching attempts history: studentId={}, quizId={}, page={}", studentId, quizId, pageable.getPageNumber());

        // 1. Kiểm tra bài Quiz có tồn tại không
        Quiz quiz = quizRepository.findById(quizId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Truy vấn phân trang các lượt thi của học viên
        Page<QuizAttempt> attemptPage = quizAttemptRepository.findByQuizIdAndStudentId(quizId, studentId, pageable);

        // 3. Tính toán các chỉ số tổng thể của học viên đối với bài thi này
        List<QuizAttempt> allAttempts = quizAttemptRepository.findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quizId, studentId);

        int attemptsUsed = (int) allAttempts.stream()
            .filter(a -> a.getStatus() != AttemptStatus.IN_PROGRESS)
            .count();

        Integer remainingRetakes = calculateRemainingRetakes(quiz.getMaxRetakes(), attemptsUsed);

        BigDecimal bestScore = allAttempts.stream()
            .filter(a -> a.getStatus() != AttemptStatus.IN_PROGRESS)
            .map(QuizAttempt::getScorePercent)
            .filter(Objects::nonNull)
            .max(BigDecimal::compareTo)
            .orElse(BigDecimal.ZERO);

        boolean hasPassed = allAttempts.stream()
            .anyMatch(a -> Boolean.TRUE.equals(a.getPassed()) || (a.getScorePercent() != null && a.getScorePercent().compareTo(quiz.getPassingScorePercent()) >= 0));
        
        // 4. Ánh xạ danh sách phân trang
        List<AttemptHistoryItemResponse> attemptItems = attemptPage.getContent().stream()
            .map(a -> AttemptHistoryItemResponse.builder()
                    .attemptId(a.getId())
                    .attemptNumber(a.getAttemptNumber())
                    .status(a.getStatus())
                    .totalScore(a.getTotalScore())
                    .maxScore(a.getMaxScore())
                    .scorePercent(a.getScorePercent())
                    .passed(a.getPassed())
                    .startedAt(a.getStartedAt())
                    .submittedAt(a.getSubmittedAt())
                    .build())
            .toList();

        // 5. Đóng gói Pagination Metadata
        PaginationMetadata pagination = PaginationMetadata.builder()
                .page(attemptPage.getNumber())
                .size(attemptPage.getSize())
                .totalElements(attemptPage.getTotalElements())
                .totalPages(attemptPage.getTotalPages())
                .last(attemptPage.isLast())
                .build();

        QuizAttemptsHistoryData data = QuizAttemptsHistoryData.builder()
                .quizId(quiz.getId())
                .maxRetakes(quiz.getMaxRetakes())
                .remainingRetakes(remainingRetakes)
                .bestScore(bestScore)
                .hasPassed(hasPassed)
                .attempts(attemptItems)
                .build();

        return QuizAttemptsHistoryResponse.builder()
                .data(data)
                .pagination(pagination)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AttemptDetailResponse getAttemptDetail(UUID studentId, UUID attemptId) {
        log.info("Fetching attempt review details: studentId={}, attemptId={}", studentId, attemptId);

        // 1. Tìm thông tin phiên thi
        QuizAttempt attempt = quizAttemptRepository.findById(attemptId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.ATTEMPT_NOT_FOUND));

        // 2. Kiểm tra quyền sở hữu
        if (!attempt.getStudentId().equals(studentId)) {
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);
        }

        // 3. Chặn xem đáp án khi đang thi
        if (attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
            log.warn("Security Alert: Student {} attempted to view answers for in-progress attempt {}", studentId, attemptId);
            throw new AssessmentException(
                AssessmentErrorCode.ATTEMPT_STILL_IN_PROGRESS,
                "Không thể xem đáp án và lời giải khi bài thi đang trong thời gian làm bài."
            );
        }

        // 4. Lấy danh sách câu trả lời đã lưu của học viên
        List<StudentAnswer> studentAnswers = studentAnswerRepository.findByAttemptId(attemptId);
        Map<UUID, StudentAnswer> answerMap = studentAnswers.stream()
            .collect(Collectors.toMap(
                sa -> sa.getQuestion().getId(),
                sa -> sa,
                (existing, replace) -> existing
            ));

        // 5. Lấy cấu trúc đề thi và đối soát lời giải chi tiết
        Quiz quiz = attempt.getQuiz();
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());
        List<QuestionReviewDetailResponse> reviewDetails = new ArrayList<>();

        for (QuizQuestion qq : quizQuestions) {
            Question q = qq.getQuestion();
            StudentAnswer sa = answerMap.get(q.getId());

            List<UUID> selectedIds = Collections.emptyList();
            if (sa != null && sa.getSelectedAnswerIds() != null && !sa.getSelectedAnswerIds().isBlank()) {
                try {
                    selectedIds = objectMapper.readValue(
                        sa.getSelectedAnswerIds(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, UUID.class)
                    );
                } catch (Exception ignored) {}
            }

            List<UUID> correctIds = q.getAnswers().stream()
                .filter(Answer::isCorrect)
                .map(Answer::getId)
                .toList();

            boolean isCorrect = sa != null && Boolean.TRUE.equals(sa.getIsCorrect());
            BigDecimal scoreEarned = sa != null && sa.getScoreEarned() != null ? sa.getScoreEarned() : BigDecimal.ZERO;
            BigDecimal points = qq.getPoints() != null ? qq.getPoints() : BigDecimal.valueOf(1.00);

            reviewDetails.add(QuestionReviewDetailResponse.builder()
                .questionId(q.getId())
                .questionText(q.getQuestionText())
                .questionType(q.getQuestionType())
                .isCorrect(isCorrect)
                .points(points)
                .scoreEarned(scoreEarned)
                .selectedAnswerIds(selectedIds)
                .correctAnswerIds(correctIds)
                .explanation(q.getExplanation())
                .build());
        }

        return AttemptDetailResponse.builder()
                .attemptId(attempt.getId())
                .quizId(quiz.getId())
                .attemptNumber(attempt.getAttemptNumber())
                .status(attempt.getStatus())
                .totalScore(attempt.getTotalScore())
                .maxScore(attempt.getMaxScore())
                .scorePercent(attempt.getScorePercent())
                .passingScorePercent(quiz.getPassingScorePercent())
                .passed(attempt.getPassed())
                .startedAt(attempt.getStartedAt())
                .submittedAt(attempt.getSubmittedAt())
                .reviewDetails(reviewDetails)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public QuizSummaryResponse getQuizSummary(UUID quizId) {
        log.info("Internal OpenFeign call: fetching quiz summary for quizId={}", quizId);

        // 1. Tìm thông tin bài Quiz
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Lấy danh sách câu hỏi gán trong Quiz và tính tổng điểm tối đa
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId);
        int totalQuestions = quizQuestions.size();
        BigDecimal maxScore = quizQuestions.stream()
                .map(q -> q.getPoints() != null ? q.getPoints() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return QuizSummaryResponse.builder()
                .quizId(quiz.getId())
                .title(quiz.getTitle())
                .status(quiz.getStatus())
                .durationMinutes(quiz.getDurationMinutes())
                .passingScorePercent(quiz.getPassingScorePercent())
                .totalQuestions(totalQuestions)
                .maxScore(maxScore)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CourseAssessmentMetricsResponse getCourseAssessmentMetrics(UUID courseId) {
        log.info("Calculating course assessment metrics for courseId={}", courseId);

        // 1. Tìm toàn bộ các bài Quiz thuộc về khóa học
        List<Quiz> quizzes = quizRepository.findByCourseId(courseId);
        if (quizzes.isEmpty()) {
            return CourseAssessmentMetricsResponse.builder()
                    .courseId(courseId)
                    .totalAttempts(0L)
                    .totalPassed(0L)
                    .passRatePercent(BigDecimal.ZERO)
                    .averageScorePercent(BigDecimal.ZERO)
                    .scoreDistribution(Map.of("0-49%", 0L, "50-69%", 0L, "70-89%", 0L, "90-100%", 0L))
                    .hardestQuestions(Collections.emptyList())
                    .build();
        }
        List<UUID> quizIds = quizzes.stream().map(Quiz::getId).toList();

        // 2. Lấy toàn bộ các lượt thi đã kết thúc của các Quiz này
        List<QuizAttempt> attempts = quizAttemptRepository.findByQuizIdInAndStatusIn(
            quizIds,
            List.of(AttemptStatus.GRADED, AttemptStatus.TIMED_OUT)
        );

        long totalAttempts = attempts.size();
        if (totalAttempts == 0) {
            return CourseAssessmentMetricsResponse.builder()
                    .courseId(courseId)
                    .totalAttempts(0L)
                    .totalPassed(0L)
                    .passRatePercent(BigDecimal.ZERO)
                    .averageScorePercent(BigDecimal.ZERO)
                    .scoreDistribution(Map.of("0-49%", 0L, "50-69%", 0L, "70-89%", 0L, "90-100%", 0L))
                    .hardestQuestions(Collections.emptyList())
                    .build();
        }

        // 3. Tính số lượt thi đạt và tỷ lệ vượt qua
        long totalPassed = attempts.stream()
                .filter(a -> Boolean.TRUE.equals(a.getPassed()))
                .count();
        
        BigDecimal passRate = BigDecimal.valueOf(totalPassed)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);
        
        // 4. Tính điểm phần trăm trung bình toàn khóa
        BigDecimal totalScorePercentSum = attempts.stream()
                .map(QuizAttempt::getScorePercent)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgScore = totalScorePercentSum.divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);

        // 5. Thống kê phổ điểm phân bố
        long count0to49 = 0;
        long count50to69 = 0;
        long count70to89 = 0;
        long count90to100 = 0;

        for (QuizAttempt a : attempts) {
            double score = a.getScorePercent() != null ? a.getScorePercent().doubleValue() : 0.0;
            if (score < 50.0) {
                count0to49++;
            } else if (score < 70.0) {
                count50to69++;
            } else if (score < 90.0) {
                count70to89++;
            } else {
                count90to100++;
            }
        }

        Map<String, Long> scoreDistribution = new LinkedHashMap<>();
        scoreDistribution.put("0-49%", count0to49);
        scoreDistribution.put("50-69%", count50to69);
        scoreDistribution.put("70-89%", count70to89);
        scoreDistribution.put("90-100%", count90to100);

        // 6. Phân tích các câu hỏi khó nhất (tỷ lệ trả lời sai cao nhất)
        List<UUID> attemptIds = attempts.stream().map(QuizAttempt::getId).toList();
        List<StudentAnswer> studentAnswers = studentAnswerRepository.findByAttemptIdIn(attemptIds);

        Map<UUID, Long> totalPerQuestion = studentAnswers.stream()
            .collect(Collectors.groupingBy(sa -> sa.getQuestion().getId(), Collectors.counting()));

        Map<UUID, Long> incorrectPerQuestion = studentAnswers.stream()
            .filter(sa -> !Boolean.TRUE.equals(sa.getIsCorrect()))
            .collect(Collectors.groupingBy(sa -> sa.getQuestion().getId(), Collectors.counting()));

        List<HardestQuestionMetric> hardestQuestions = totalPerQuestion.entrySet().stream()
            .map(entry -> {
                UUID qId = entry.getKey();
                long total = entry.getValue();
                long incorrect = incorrectPerQuestion.getOrDefault(qId, 0L);
                BigDecimal incorrectRate = (total > 0)
                    ? BigDecimal.valueOf(incorrect).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

                return HardestQuestionMetric.builder()
                    .questionId(qId)
                    .incorrectRatePercent(incorrectRate)
                    .build();
            })
            .sorted((a, b) -> b.getIncorrectRatePercent().compareTo(a.getIncorrectRatePercent()))
            .limit(5)
            .toList();

        return CourseAssessmentMetricsResponse.builder()
            .courseId(courseId)
            .totalAttempts(totalAttempts)
            .totalPassed(totalPassed)
            .passRatePercent(passRate)
            .averageScorePercent(avgScore)
            .scoreDistribution(scoreDistribution)
            .hardestQuestions(hardestQuestions)
            .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ChapterQuizzesResponse getQuizzesByChapter(UUID chapterId) {
        log.info("Internal OpenFeign call: fetching quizzes for chapterId={}", chapterId);

        // 1. Tìm các bài quiz thuộc chapter
        List<Quiz> quizzes = quizRepository.findByChapterId(chapterId);

        // 2. Map sang danh sách tóm tắt QuizSummaryResponse
        List<QuizSummaryResponse> quizSummaries = quizzes.stream()
            .map(quiz -> {
                List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());
                int totalQuestions = quizQuestions.size();
                BigDecimal maxScore = quizQuestions.stream()
                    .map(q -> q.getPoints() != null ? q.getPoints() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                
                return QuizSummaryResponse.builder()
                    .quizId(quiz.getId())
                    .title(quiz.getTitle())
                    .status(quiz.getStatus())
                    .durationMinutes(quiz.getDurationMinutes())
                    .passingScorePercent(quiz.getPassingScorePercent())
                    .totalQuestions(totalQuestions)
                    .maxScore(maxScore)
                    .build();
            })
            .toList();
            
        return ChapterQuizzesResponse.builder()
            .chapterId(chapterId)
            .quizzes(quizSummaries)
            .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InstructorQuizDetailResponse getInstructorQuizDetail(UUID instructorId, UUID quizId) {
        log.info("Instructor {} fetching quiz detail: quizId={}", instructorId, quizId);

        // 1. Tìm thông tin bài Quiz
        Quiz quiz = quizRepository.findById(quizId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Lấy danh sách câu hỏi gán trong đề thi theo thứ tự questionOrder
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId);
        int totalQuestions = quizQuestions.size();
        BigDecimal maxScore = quizQuestions.stream()
            .map(q -> q.getPoints() != null ? q.getPoints() : BigDecimal.ZERO)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 3. Ánh xạ danh sách câu hỏi kèm đáp án
        List<InstructorQuizQuestionItemResponse> questionItems = quizQuestions.stream()
            .map(qq -> {
                Question q = qq.getQuestion();
                List<AnswerResponse> answerResponses = q.getAnswers().stream()
                    .map(a -> AnswerResponse.builder()
                        .id(a.getId())
                        .answerText(a.getAnswerText())
                        .isCorrect(a.isCorrect())
                        .displayOrder(a.getDisplayOrder())
                        .build())
                    .toList();

                    return InstructorQuizQuestionItemResponse.builder()
                        .id(qq.getId())
                        .questionId(q.getId())
                        .questionText(q.getQuestionText())
                        .questionType(q.getQuestionType())
                        .questionOrder(qq.getQuestionOrder())
                        .points(qq.getPoints())
                        .explanation(q.getExplanation())
                        .answers(answerResponses)
                        .build();
                })
                .toList();

        return InstructorQuizDetailResponse.builder()
            .id(quiz.getId())
            .courseId(quiz.getCourseId())
            .chapterId(quiz.getChapterId())
            .title(quiz.getTitle())
            .description(quiz.getDescription())
            .durationMinutes(quiz.getDurationMinutes())
            .passingScorePercent(quiz.getPassingScorePercent())
            .maxRetakes(quiz.getMaxRetakes())
            .status(quiz.getStatus())
            .totalQuestions(totalQuestions)
            .maxScore(maxScore)
            .createdAt(quiz.getCreatedAt())
            .questions(questionItems)
            .build();
    }

    @Override
    @Transactional
    public QuizResponse updateQuiz(UUID instructorId, UUID quizId, UpdateQuizRequest request) {
        log.info("Instructor {} updating quiz: quizId={}", instructorId, quizId);

        // 1. Tìm thông tin bài Quiz
        Quiz quiz = quizRepository.findById(quizId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Chặn sửa khi bài thi đã PUBLISHED
        if (quiz.getStatus() == QuizStatus.PUBLISHED) {
            log.warn("Cannot update quiz {} because it is already PUBLISHED", quizId);
            throw new AssessmentException(AssessmentErrorCode.QUIZ_FROZEN);
        }

        // 3. Cập nhật các thông số cấu hình bài thi
        quiz.setTitle(request.getTitle().trim());
        quiz.setDescription(request.getDescription());
        quiz.setDurationMinutes(request.getDurationMinutes());
        quiz.setPassingScorePercent(request.getPassingScorePercent());
        quiz.setMaxRetakes(request.getMaxRetakes());
        Quiz savedQuiz = quizRepository.saveAndFlush(quiz);

        // 4. Cập nhật danh sách câu hỏi gán trong đề
        int totalQuestions = 0;
        BigDecimal maxScore = BigDecimal.ZERO;

        if (request.getQuestionAssignments() != null) {
            // Xóa danh sách câu hỏi cũ của quiz này
            quizQuestionRepository.deleteByQuizId(quizId);
            quizQuestionRepository.flush();

            // Gán danh sách câu hỏi mới
            for (QuestionAssignmentRequest assignReq : request.getQuestionAssignments()) {
                Question question = questionRepository.findByIdAndIsDeletedFalse(assignReq.getQuestionId())
                    .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUESTION_NOT_FOUND));

                QuizQuestion quizQuestion = QuizQuestion.builder()
                    .quiz(savedQuiz)
                    .question(question)
                    .questionOrder(assignReq.getQuestionOrder() != null ? assignReq.getQuestionOrder() : (totalQuestions + 1))
                    .points(assignReq.getPoints() != null ? assignReq.getPoints() : question.getDefaultPoints())
                    .build();

                quizQuestionRepository.save(quizQuestion);
                totalQuestions++;
                maxScore = maxScore.add(quizQuestion.getPoints());
            }
        } else {
            // Nếu không gửi danh sách mới thì giữ nguyên số lượng và tính lại maxScore
            List<QuizQuestion> currentQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quizId);
            totalQuestions = currentQuestions.size();
            maxScore = currentQuestions.stream()
                .map(q -> q.getPoints() != null ? q.getPoints() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        return QuizResponse.builder()
                .id(savedQuiz.getId())
                .courseId(savedQuiz.getCourseId())
                .chapterId(savedQuiz.getChapterId())
                .title(savedQuiz.getTitle())
                .description(savedQuiz.getDescription())
                .durationMinutes(savedQuiz.getDurationMinutes())
                .passingScorePercent(savedQuiz.getPassingScorePercent())
                .maxRetakes(savedQuiz.getMaxRetakes())
                .status(savedQuiz.getStatus())
                .totalQuestions(totalQuestions)
                .maxScore(maxScore)
                .createdAt(savedQuiz.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public QuizAnalyticsResponse getQuizAnalytics(UUID instructorId, UUID quizId) {
        log.info("Instructor {} fetching quiz analytics for quizId={}", instructorId, quizId);

        // 1. Tìm thông tin bài Quiz
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUIZ_NOT_FOUND));

        // 2. Lấy các lượt thi đã kết thúc của bài quiz này
        List<QuizAttempt> attempts = quizAttemptRepository.findByQuizIdInAndStatusIn(
            List.of(quizId),
            List.of(AttemptStatus.GRADED, AttemptStatus.TIMED_OUT)
        );

        long totalAttempts = attempts.size();
        if (totalAttempts == 0) {
            return QuizAnalyticsResponse.builder()
                .quizId(quiz.getId())
                .title(quiz.getTitle())
                .totalAttempts(0L)
                .totalPassed(0L)
                .passRatePercent(BigDecimal.ZERO)
                .averageScorePercent(BigDecimal.ZERO)
                .scoreDistribution(Map.of("0-49%", 0L, "50-69%", 0L, "70-89%", 0L, "90-100%", 0L))
                .hardestQuestions(Collections.emptyList())
                .build();
        }

        // 3. Tính số lượt thi đạt và tỷ lệ vượt qua
        long totalPassed = attempts.stream()
            .filter(a -> Boolean.TRUE.equals(a.getPassed()))
            .count();

        BigDecimal passRate = BigDecimal.valueOf(totalPassed)
            .multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);

        // 4. Tính điểm phần trăm trung bình
        BigDecimal totalScorePercentSum = attempts.stream()
            .map(QuizAttempt::getScorePercent)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgScore = totalScorePercentSum.divide(BigDecimal.valueOf(totalAttempts), 2, RoundingMode.HALF_UP);

        // 5. Thống kê phổ điểm phân bố
        long count0to49 = 0;
        long count50to69 = 0;
        long count70to89 = 0;
        long count90to100 = 0;

        for (QuizAttempt a : attempts) {
            double score = a.getScorePercent() != null ? a.getScorePercent().doubleValue() : 0.0;
            if (score < 50.0) {
                count0to49++;
            } else if (score < 70.0) {
                count50to69++;
            } else if (score < 90.0) {
                count70to89++;
            } else {
                count90to100++;
            }
        }

        Map<String, Long> scoreDistribution = new LinkedHashMap<>();
        scoreDistribution.put("0-49%", count0to49);
        scoreDistribution.put("50-69%", count50to69);
        scoreDistribution.put("70-89%", count70to89);
        scoreDistribution.put("90-100%", count90to100);

        // 6. Phân tích các câu hỏi khó nhất trong đề thi
        List<UUID> attemptIds = attempts.stream().map(QuizAttempt::getId).toList();
        List<StudentAnswer> studentAnswers = studentAnswerRepository.findByAttemptIdIn(attemptIds);

        Map<UUID, Long> totalPerQuestion = studentAnswers.stream()
            .collect(Collectors.groupingBy(sa -> sa.getQuestion().getId(), Collectors.counting()));

        Map<UUID, Long> incorrectPerQuestion = studentAnswers.stream()
            .filter(sa -> !Boolean.TRUE.equals(sa.getIsCorrect()))
            .collect(Collectors.groupingBy(sa -> sa.getQuestion().getId(), Collectors.counting()));

        List<HardestQuestionMetric> hardestQuestions = totalPerQuestion.entrySet().stream()
            .map(entry -> {
                UUID qId = entry.getKey();
                long total = entry.getValue();
                long incorrect = incorrectPerQuestion.getOrDefault(qId, 0L);
                BigDecimal incorrectRate = (total > 0)
                    ? BigDecimal.valueOf(incorrect).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(total), 2,
                    RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

                return HardestQuestionMetric.builder()
                    .questionId(qId)
                    .incorrectRatePercent(incorrectRate)
                    .build();
            })
            .sorted((a, b) -> b.getIncorrectRatePercent().compareTo(a.getIncorrectRatePercent()))
            .limit(5)
            .toList();

        return QuizAnalyticsResponse.builder()
                .quizId(quiz.getId())
                .title(quiz.getTitle())
                .totalAttempts(totalAttempts)
                .totalPassed(totalPassed)
                .passRatePercent(passRate)
                .averageScorePercent(avgScore)
                .scoreDistribution(scoreDistribution)
                .hardestQuestions(hardestQuestions)
                .build();
    }
}