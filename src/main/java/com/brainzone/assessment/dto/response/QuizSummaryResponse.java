package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

import com.brainzone.assessment.enums.QuizStatus;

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
public class QuizSummaryResponse {
    private UUID quizId;
    private String title;
    private QuizStatus status;
    private Integer durationMinutes;
    private BigDecimal passingScorePercent;
    private Integer totalQuestions;
    private BigDecimal maxScore;
}