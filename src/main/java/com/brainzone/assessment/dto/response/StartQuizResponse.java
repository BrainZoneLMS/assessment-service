package com.brainzone.assessment.dto.response;

import java.time.Instant;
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
public class StartQuizResponse {
    private UUID attemptId;
    private UUID quizId;
    private Integer attemptNumber;
    private Integer durationMinutes;
    private Instant startedAt;
    private Instant expiresAt;
    private Long remainingSeconds;
    private Integer totalQuestions;
    private List<ExamQuestionResponse> questions;
}