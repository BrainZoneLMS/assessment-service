package com.brainzone.assessment.service.impl;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.dto.request.CreateQuestionBankRequest;
import com.brainzone.assessment.dto.response.QuestionBankResponse;
import com.brainzone.assessment.entity.QuestionBank;
import com.brainzone.assessment.repository.QuestionBankRepository;
import com.brainzone.assessment.service.QuestionBankService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
                                                                                                                                                    
@Service                                                                                                                                              
@RequiredArgsConstructor                                                                                                                           
@Slf4j                                                                                                                                                
public class QuestionBankServiceImpl implements QuestionBankService {                                                                                 
                                                                                                                                                        
    private final QuestionBankRepository questionBankRepository;                                                                                      
                                                                                                                                                        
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
}
