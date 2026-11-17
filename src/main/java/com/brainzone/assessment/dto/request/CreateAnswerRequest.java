package com.brainzone.assessment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateAnswerRequest {                                                                                                                 
                                                                                                                                                        
    @NotBlank(message = "Nội dung phương án không được để trống")                                                                                     
    private String answerText;                                                                                                                        
                                                                                                                                                        
    @NotNull(message = "Phải xác định phương án đúng hay sai")                                                                                        
    private Boolean isCorrect;                                                                                                                        
                                                                                                                                                        
    @Builder.Default                                                                                                                                  
    private Integer displayOrder = 0;                                                                                                                 
} 