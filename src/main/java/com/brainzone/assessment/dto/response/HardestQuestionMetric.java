package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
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
public class HardestQuestionMetric {
    private UUID questionId;
    private BigDecimal incorrectRatePercent;
}