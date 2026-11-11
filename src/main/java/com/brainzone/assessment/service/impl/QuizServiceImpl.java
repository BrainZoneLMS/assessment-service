package com.brainzone.assessment.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.request.QuestionAssignmentRequest;
import com.brainzone.assessment.dto.response.PublishQuizResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.enums.QuizStatus;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.QuizRepository;
import com.brainzone.assessment.service.QuizService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuizServiceImpl implements QuizService {
    private final QuizRepository quizRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final QuestionRepository questionRepository;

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
}