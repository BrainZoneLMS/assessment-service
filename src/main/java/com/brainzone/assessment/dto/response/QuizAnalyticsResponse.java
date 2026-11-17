package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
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
public class QuizAnalyticsResponse {
    private UUID quizId;
    private String title;
    private Long totalAttempts;
    private Long totalPassed;
    private BigDecimal passRatePercent;
    private BigDecimal averageScorePercent;
    private Map<String, Long> scoreDistribution;
    private List<HardestQuestionMetric> hardestQuestions;
}