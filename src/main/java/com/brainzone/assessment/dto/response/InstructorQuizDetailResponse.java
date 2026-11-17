package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
public class InstructorQuizDetailResponse {
    private UUID id;
    private UUID courseId;
    private UUID chapterId;
    private String title;
    private String description;
    private Integer durationMinutes;
    private BigDecimal passingScorePercent;
    private Integer maxRetakes;
    private QuizStatus status;
    private Integer totalQuestions;
    private BigDecimal maxScore;
    private Instant createdAt;
    private List<InstructorQuizQuestionItemResponse> questions;
}