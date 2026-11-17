package com.brainzone.assessment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
public class CreateQuestionBankRequest {                                                                                                              
                                                                                                                                                        
    @NotBlank(message = "Tên ngân hàng câu hỏi không được để trống")                                                                                  
    @Size(max = 255, message = "Tên ngân hàng câu hỏi không vượt quá 255 ký tự")                                                                      
    private String name;                                                                                                                              
                                                                                                                                                        
    private String description;                                                                                                                       
} 