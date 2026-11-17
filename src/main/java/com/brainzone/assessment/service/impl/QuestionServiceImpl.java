package com.brainzone.assessment.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.dto.request.CreateAnswerRequest;
import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.request.UpdateQuestionRequest;
import com.brainzone.assessment.dto.response.AnswerResponse;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.QuestionBank;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.enums.QuizStatus;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.QuestionBankRepository;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.service.QuestionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuestionServiceImpl implements QuestionService {
    private final QuestionBankRepository questionBankRepository;
    private final QuestionRepository questionRepository;
    private final QuizQuestionRepository quizQuestionRepository;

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

    @Override
    @Transactional
    public QuestionResponse updateQuestion(UUID instructorId, UUID questionId, UpdateQuestionRequest request) {
        log.info("Updating question: instructorId={}, questionId={}", instructorId, questionId);

        // 1. Kiểm tra câu hỏi có tồn tại và chưa bị xóa mềm                                                                                              
        Question question = questionRepository.findByIdAndIsDeletedFalse(questionId)                                                                      
                .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUESTION_NOT_FOUND));                                                      

        // 2. Giảng viên phải là chủ ngân hàng chứa câu hỏi này                                                              
        if (!question.getBank().getInstructorId().equals(instructorId)) {                                                                                 
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);                                                                       
        }                                                                                                                                                 

        // 3. Chặn sửa nếu câu hỏi đang gán vào Quiz đã PUBLISHED                                                  
        List<QuizQuestion> linkedQuizzes = quizQuestionRepository.findByQuestionId(questionId);                                                           
        boolean isLinkedToPublishedQuiz = linkedQuizzes.stream()                                                                                          
                .anyMatch(qq -> qq.getQuiz().getStatus() == QuizStatus.PUBLISHED);                                                                        
        if (isLinkedToPublishedQuiz) {                                                                                                                    
            log.warn("Question {} cannot be updated because it belongs to a PUBLISHED quiz", questionId);                                    
            throw new AssessmentException(AssessmentErrorCode.QUIZ_FROZEN);                                                                               
        }                                                                                                                                                 

        // 4. Thẩm định quy tắc khảo thí                                                                                                  
        validateQuestionAnswers(request.getQuestionType(), request.getAnswers());                                                                         

        // 5. Cập nhật thông tin câu hỏi                                                                                                                  
        question.setQuestionText(request.getQuestionText().trim());                                                                                       
        question.setQuestionType(request.getQuestionType());                                                                                              
        question.setDefaultPoints(request.getDefaultPoints());                                                                                            
        question.setExplanation(request.getExplanation()); 

        // 6. Cập nhật các phương án trả lời                                                                       
        question.getAnswers().clear();                                                                                                                    
        for (CreateAnswerRequest ansReq : request.getAnswers()) {                                                                                         
            Answer answer = Answer.builder()                                                                                                              
                    .question(question)                                                                                                                   
                    .answerText(ansReq.getAnswerText().trim())                                                                                            
                    .isCorrect(Boolean.TRUE.equals(ansReq.getIsCorrect()))                                                                                
                    .displayOrder(ansReq.getDisplayOrder() != null ? ansReq.getDisplayOrder() : 0)                                                        
                    .build();                                                                                                                             
            question.getAnswers().add(answer);                                                                                                            
        }                                                                                                                                                 
        // 7. Lưu vào Database                                                                                                                            
        Question savedQuestion = questionRepository.saveAndFlush(question);                                                                               
                                                                                                                                                          
        // 8. Ánh xạ trả về Response DTO                                                                                                                  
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

    @Override
    @Transactional
    public void deleteQuestion(UUID instructorId, UUID questionId) {
        log.info("Soft-deleting question: instructorId={}, questionId={}", instructorId, questionId);

        // 1. Kiểm tra câu hỏi có tồn tại và chưa bị xóa mềm
        Question question = questionRepository.findByIdAndIsDeletedFalse(questionId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUESTION_NOT_FOUND));

        // 2. Thẩm định quyền sở hữu (Chỉ chủ ngân hàng mới được xóa)
        if (!question.getBank().getInstructorId().equals(instructorId)) {
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);
        }

        // 3. Chặn xóa nếu câu hỏi đang nằm trong Quiz đã PUBLISHED
        List<QuizQuestion> linkedQuizzes = quizQuestionRepository.findByQuestionId(questionId);
        boolean isLinkedToPublishedQuiz = linkedQuizzes.stream()
            .anyMatch(qq -> qq.getQuiz().getStatus() == QuizStatus.PUBLISHED);

        if (isLinkedToPublishedQuiz) {
            log.warn("Cannot delete question {} because it belongs to a PUBLISHED quiz", questionId);
            throw new AssessmentException(AssessmentErrorCode.QUIZ_FROZEN);
        }

        // 4. Thực hiện xóa mềm
        question.setDeleted(true);
        questionRepository.saveAndFlush(question);
        log.info("Question {} soft deleted successfully", questionId);
    }
}