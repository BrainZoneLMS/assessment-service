package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.util.List;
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
public class QuizAttemptsHistoryData {
    private UUID quizId;
    private Integer maxRetakes;
    private Integer remainingRetakes;
    private BigDecimal bestScore;
    private Boolean hasPassed;
    private List<AttemptHistoryItemResponse> attempts;
}