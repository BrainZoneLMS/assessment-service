package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.brainzone.assessment.enums.AttemptStatus;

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
public class AttemptHistoryItemResponse {
    private UUID attemptId;
    private Integer attemptNumber;
    private AttemptStatus status;
    private BigDecimal totalScore;
    private BigDecimal maxScore;
    private BigDecimal scorePercent;
    private Boolean passed;
    private Instant startedAt;
    private Instant submittedAt;
}