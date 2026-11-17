package com.brainzone.assessment.service.impl;

import java.util.UUID;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.dto.request.CreateQuestionBankRequest;
import com.brainzone.assessment.dto.response.QuestionBankResponse;
import com.brainzone.assessment.dto.response.PaginationMetadata;
import com.brainzone.assessment.dto.response.QuestionBankPageResponse;
import com.brainzone.assessment.dto.response.AnswerResponse;
import com.brainzone.assessment.dto.response.QuestionBankDetailResponse;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.QuestionBank;
import com.brainzone.assessment.exception.AssessmentErrorCode;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.repository.QuestionBankRepository;
import com.brainzone.assessment.repository.QuestionRepository;
import com.brainzone.assessment.service.QuestionBankService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
                                                                                                                                                    
@Service                                                                                                                                              
@RequiredArgsConstructor                                                                                                                           
@Slf4j                                                                                                                                                
public class QuestionBankServiceImpl implements QuestionBankService {                                                                                 
                                                                                                                                                        
    private final QuestionBankRepository questionBankRepository;
    private final QuestionRepository questionRepository;                                                                                      
                                                                                                                                                        
    @Override                                                                                                                                         
    @Transactional                                                                                                                                    
    public QuestionBankResponse createQuestionBank(UUID instructorId, CreateQuestionBankRequest request) {                                            
        log.info("Creating new question bank: instructorId={}, name={}", instructorId, request.getName());                                            
                                                                                                                                                        
        QuestionBank bank = QuestionBank.builder()                                                                                                    
                .instructorId(instructorId)                                                                                                           
                .name(request.getName().trim())                                                                                                       
                .description(request.getDescription())                                                                                                
                .isDeleted(false)                                                                                                                     
                .build();                                                                                                                             
                                                                                                                                                        
        QuestionBank savedBank = questionBankRepository.saveAndFlush(bank);                                                                                   
                                                                                                                                                        
        return QuestionBankResponse.builder()                                                                                                         
                .id(savedBank.getId())
                .instructorId(savedBank.getInstructorId())
                .name(savedBank.getName())
                .description(savedBank.getDescription())
                .createdAt(savedBank.getCreatedAt())
                .build();
    }


    @Transactional(readOnly = true)
    public QuestionBankPageResponse getQuestionBanks(UUID instructorId, String keyword, Pageable pageable) {
        log.info("Fetching question banks for instructorId={}, keyword='{}', pageable={}", instructorId, keyword, pageable);

        Page<QuestionBank> page = questionBankRepository.searchByInstructor(instructorId, keyword, pageable);

        List<QuestionBankResponse> items = page.getContent().stream()
            .map(bank -> {
                long totalQuestions = questionRepository.countByBankIdAndIsDeletedFalse(bank.getId());
                return QuestionBankResponse.builder()
                        .id(bank.getId())
                        .instructorId(bank.getInstructorId())
                        .name(bank.getName())
                        .description(bank.getDescription())
                        .createdAt(bank.getCreatedAt())
                        .totalQuestions(totalQuestions)
                        .build();
            })
            .toList();

        PaginationMetadata pagination = PaginationMetadata.builder()
            .page(page.getNumber())
            .size(page.getSize())
            .totalElements(page.getTotalElements())
            .totalPages(page.getTotalPages())
            .last(page.isLast())
            .build();
        
        return QuestionBankPageResponse.builder()
            .data(items)
            .pagination(pagination)
            .build();
    }

    @Override
    @Transactional(readOnly = true)
    public QuestionBankDetailResponse getQuestionBankDetail(UUID instructorId, UUID bankId) {
        log.info("Fetching question bank detail: instructorId={}, bankId={}", instructorId, bankId);

        // 1. Kiểm tra ngân hàng tồn tại và chưa bị xóa mềm
        QuestionBank bank = questionBankRepository.findByIdAndIsDeletedFalse(bankId)
            .orElseThrow(() -> new AssessmentException(AssessmentErrorCode.QUESTION_BANK_NOT_FOUND));

        // 2. Thẩm định quyền sở hữu tài nguyên
        if (!bank.getInstructorId().equals(instructorId)) {
            throw new AssessmentException(AssessmentErrorCode.FORBIDDEN_OPERATION);
        }

        // 3. Lấy danh sách câu hỏi còn hoạt động trong ngân hàng
        List<Question> questions = questionRepository.findByBankIdAndIsDeletedFalse(bankId);

        // 4. Ánh xạ danh sách câu hỏi kèm đáp án
        List<QuestionResponse> questionResponses = questions.stream()
                .map(q -> {
                    List<AnswerResponse> answerResponses = q.getAnswers().stream()
                            .map(a -> AnswerResponse.builder()
                                    .id(a.getId())
                                    .answerText(a.getAnswerText())
                                    .isCorrect(a.isCorrect())
                                    .displayOrder(a.getDisplayOrder())
                                    .build())
                            .toList();

                    return QuestionResponse.builder()
                            .id(q.getId())
                            .bankId(bank.getId())
                            .questionText(q.getQuestionText())
                            .questionType(q.getQuestionType())
                            .defaultPoints(q.getDefaultPoints())
                            .explanation(q.getExplanation())
                            .answers(answerResponses)
                            .createdAt(q.getCreatedAt())
                            .build();
                })
                .toList();

        return QuestionBankDetailResponse.builder()
                .id(bank.getId())
                .instructorId(bank.getInstructorId())
                .name(bank.getName())
                .description(bank.getDescription())
                .createdAt(bank.getCreatedAt())
                .totalQuestions(questionResponses.size())
                .questions(questionResponses)
                .build();

    }
}
