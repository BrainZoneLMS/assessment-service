package com.brainzone.assessment.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.dto.request.CreateAnswerRequest;
import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.response.AnswerResponse;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.QuestionBank;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.QuestionBankRepository;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.service.QuestionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuestionServiceImpl implements QuestionService {
    private final QuestionBankRepository questionBankRepository;
    private final QuestionRepository questionRepository;

    @Override
    @Transactional
    public QuestionResponse createQuestion(UUID instructorId, CreateQuestionRequest request) {
        log.info("Creating question: instructorId={}, bankId={}, type={}", instructorId, request.getBankId(), request.getQuestionType());

        // 1. Kiểm tra ngân hàng câu hỏi có tồn tại và thuộc sở hữu của giảng viên không
        QuestionBank bank = questionBankRepository.findByIdAndIsDeletedFalse(request.getBankId())
                .orElseThrow(() -> new  AssessmentException(AssessmentErrorCode.QUESTION_BANK_NOT_FOUND));

        if (!bank.getInstructorId().equals(instructorId)) {
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);
        }

        // 2. Thẩm định quy tắc khảo thí
        validateQuestionAnswers(request.getQuestionType(), request.getAnswers());

        // 3. Khởi tạo đối tượng Question
        Question question = Question.builder()
                .bank(bank)
                .questionText(request.getQuestionText().trim())
                .questionType(request.getQuestionType())
                .defaultPoints(request.getDefaultPoints())
                .explanation(request.getExplanation())
                .isDeleted(false)
                .answers(new ArrayList<>())
                .build();

        // 4. Ánh xạ các phương án trả lời Answer
        for (CreateAnswerRequest ansReq : request.getAnswers()) {
            Answer answer = Answer.builder()
                    .question(question)
                    .answerText(ansReq.getAnswerText().trim())
                    .isCorrect(Boolean.TRUE.equals(ansReq.getIsCorrect()))
                    .displayOrder(ansReq.getDisplayOrder() != null ? ansReq.getDisplayOrder() : 0)
                    .build();
            question.getAnswers().add(answer);
        }

        // 5. Lưu vào CSDL
        Question savedQuestion = questionRepository.saveAndFlush(question);

        // 6. Ánh xạ Response DTO
        List<AnswerResponse> answerResponses = savedQuestion.getAnswers().stream()
                .map(a -> AnswerResponse.builder()
                        .id(a.getId())
                        .answerText(a.getAnswerText())
                        .isCorrect(a.isCorrect())
                        .displayOrder(a.getDisplayOrder())
                        .build())
                .toList();

        return QuestionResponse.builder()
                .id(savedQuestion.getId())
                .bankId(savedQuestion.getBank().getId())
                .questionText(savedQuestion.getQuestionText())
                .questionType(savedQuestion.getQuestionType())
                .defaultPoints(savedQuestion.getDefaultPoints())
                .explanation(savedQuestion.getExplanation())
                .answers(answerResponses)
                .createdAt(savedQuestion.getCreatedAt())
                .build();
    }

    /**
     * Kiểm tra số lượng phương án đúng
     */

    private void validateQuestionAnswers(QuestionType questionType, List<CreateAnswerRequest> answers) {
        long correctCount = answers.stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsCorrect()))
                .count();
        
        if (questionType == QuestionType.SINGLE_CHOICE || questionType == QuestionType.TRUE_FALSE) {
            if (correctCount != 1) {
                log.warn("SINGLE_CHOICE/TRUE_FALSE must have exactly 1 correct answer. Found: {}", correctCount);
                throw new AssessmentException(AssessmentErrorCode.INVALID_QUESTION_DATA);
            }
        } else if (questionType == QuestionType.MULTIPLE_CHOICE) {
            if (correctCount < 1 || correctCount == answers.size()) {
                log.warn("MULTIPLE_CHOICE must have at least 1 correct and 1 incorrect answer. Found correct: {}", correctCount);
                throw new AssessmentException(AssessmentErrorCode.INVALID_QUESTION_DATA);
            }
        }
    }
}