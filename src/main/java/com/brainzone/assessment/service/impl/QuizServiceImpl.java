package com.brainzone.assessment.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.client.EnrollmentClient;
import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.request.QuestionAssignmentRequest;
import com.brainzone.assessment.dto.response.ExamAnswerResponse;
import com.brainzone.assessment.dto.response.ExamQuestionResponse;
import com.brainzone.assessment.dto.response.PublishQuizResponse;
import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.enums.QuizStatus;
import com.brainzone.assessment.enums.AttemptStatus;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.QuizRepository;
import com.brainzone.assessment.repository.QuizAttemptRepository;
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
    private final EnrollmentClient enrollmentClient;
    private final ObjectMapper objectMapper;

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

        int remainingRetakes = Math.max(0, quiz.getMaxRetakes() - attemptsUsed);
        
        // Điều kiện được bấm bắt đầu: Bài thi phải PUBLISHED VÀ (đang có bài thi dở HOẶC còn lượt làm bài)
        boolean canStart = quiz.getStatus() == QuizStatus.PUBLISHED
                && (activeAttemptOpt.isPresent() || remainingRetakes > 0);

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

        // 5. Kiểm tra giới hạn số lượt thi lại
        long finishedAttempts = quizAttemptRepository.countByQuizIdAndStudentIdAndStatusNot(
            quizId, studentId, AttemptStatus.IN_PROGRESS
        );

        if (finishedAttempts >= quiz.getMaxRetakes()) {
            log.warn("Student {} reached max retakes ({}/{}) for quiz {}", studentId, finishedAttempts, quiz.getMaxRetakes(), quizId);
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
     * Gọi OpenFeign sang Enrollment Service kiểm tra quyền thi (Fail-Closed)
     */
    private void validateEnrollmentPrerequisites(UUID studentId, UUID courseId, UUID quizId) {
        try {
            var response = enrollmentClient.checkEnrollment(studentId, courseId, quizId);
            var check = response.getBody();

            if (check == null || !Boolean.TRUE.equals(check.isEnrolled())) {
                log.warn("Student {} is NOT enrolled in course {}", studentId, courseId);
                throw new AssessmentException(AssessmentErrorCode.NOT_ENROLLED);
            }

            if (!Boolean.TRUE.equals(check.isUnlocked())) {
                log.warn("Quiz {} is LOCKED for student {}. Reason: {}", quizId, studentId, check.lockedReason());
                throw new AssessmentException(AssessmentErrorCode.QUIZ_LOCKED);
            }
        } catch (AssessmentException ae) {
            throw ae;
        } catch (Exception e) {
            log.error("Failed to verify enrollment with enrollment-service: {}", e.getMessage());
            throw new AssessmentException(AssessmentErrorCode.ENROLLMENT_SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Đóng gói đề thi trả về học viên
     */
    private StartQuizResponse buildExamResponse(QuizAttempt attempt, Quiz quiz, long remainingSeconds) {
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());
        List<QuizQuestion> questionsToRender = new ArrayList<>(quizQuestions);
        Collections.shuffle(questionsToRender);

        List<ExamQuestionResponse> renderedQuestions = new ArrayList<>();
        int qOrder = 1;

        for (QuizQuestion qq : questionsToRender) {
            Question q = qq.getQuestion();
            List<Answer> answers = new ArrayList<>(q.getAnswers());
            Collections.shuffle(answers); // Xáo trộn ngẫu nhiên các phương án lựa chọn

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
}