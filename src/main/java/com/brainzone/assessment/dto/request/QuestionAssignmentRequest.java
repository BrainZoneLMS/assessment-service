package com.brainzone.assessment.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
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
public class QuestionAssignmentRequest {
    @NotNull(message = "Mã câu hỏi không được để trống")
    private UUID questionId;

    @Builder.Default
    private Integer questionOrder = 1;

    @NotNull(message = "Điểm của câu hỏi không được để trống")
    @DecimalMin(value = "0.25", message = "Điểm tối thiểu là 0.25")
    @Builder.Default
    private BigDecimal points = BigDecimal.valueOf(1.00);
}