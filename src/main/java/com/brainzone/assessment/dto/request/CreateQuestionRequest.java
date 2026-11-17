package com.brainzone.assessment.dto.request;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.brainzone.assessment.enums.QuestionType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class CreateQuestionRequest {                                                                                                                  
                                                                                                                                                        
    @NotNull(message = "Mã ngân hàng câu hỏi không được để trống")                                                                                    
    private UUID bankId;                                                                                                                              
                                                                                                                                                        
    @NotBlank(message = "Nội dung câu hỏi không được để trống")                                                                                       
    private String questionText;                                                                                                                      
                                                                                                                                                        
    @NotNull(message = "Loại câu hỏi không được để trống")                                                                                            
    private QuestionType questionType;                                                                                                                
                                                                                                                                                        
    @NotNull(message = "Điểm mặc định không được để trống")                                                                                           
    @DecimalMin(value = "0.25", message = "Điểm tối thiểu của câu hỏi là 0.25")                                                                       
    @Builder.Default                                                                                                                                  
    private BigDecimal defaultPoints = BigDecimal.valueOf(1.00);                                                                                      
                                                                                                                                                        
    private String explanation;                                                                                                                       
                                                                                                                                                        
    @NotEmpty(message = "Danh sách phương án trả lời không được để trống")                                                                            
    @Size(min = 2, message = "Câu hỏi phải có ít nhất 2 phương án lựa chọn")                                                                          
    @Valid                                                                                                                                            
    private List<CreateAnswerRequest> answers;                                                                                                        
}                                                                                                                                                     
