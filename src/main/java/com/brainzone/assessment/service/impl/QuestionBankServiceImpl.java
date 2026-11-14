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
import com.brainzone.assessment.entity.QuestionBank;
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
}
