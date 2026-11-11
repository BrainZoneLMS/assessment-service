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
public class QuizOverviewResponse {
    private UUID quizId;
    private String title;
    private String description;
    private Integer durationMinutes;
    private BigDecimal passingScorePercent;
    private Integer totalQuestions;
    private BigDecimal maxScore;
    private Integer maxRetakes;
    private Integer attemptsUsed;
    private Integer remainingRetakes;
    private BigDecimal bestScore;
    private Boolean hasPassed;
    private Boolean canStart;
    private UUID activeAttemptId;
}