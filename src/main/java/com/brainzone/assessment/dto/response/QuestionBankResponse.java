package com.brainzone.assessment.dto.response;

import java.time.Instant;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter 
@Setter                                                                                                                                            
@NoArgsConstructor                                                                                                                                 
@AllArgsConstructor                                                                                                                                   
@Builder                                                                                                                                              
public class QuestionBankResponse {                                                                                                                   
    private UUID id;                                                                                                                                  
    private UUID instructorId;                                                                                                                        
    private String name;                                                                                                                              
    private String description;                                                                                                                       
    private Instant createdAt;
    private Long totalQuestions;                                                                                                                        
}