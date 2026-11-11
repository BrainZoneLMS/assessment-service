package com.brainzone.assessment.service.impl;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.request.QuestionAssignmentRequest;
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
}