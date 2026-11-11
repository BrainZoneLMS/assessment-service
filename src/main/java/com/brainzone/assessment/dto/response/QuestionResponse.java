package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.brainzone.assessment.enums.QuestionType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder public class QuestionResponse {
    private UUID id;
    private UUID bankId;
    private String questionText;
    private QuestionType questionType;
    private BigDecimal defaultPoints;
    private String explanation;
    private List<AnswerResponse> answers;
    private Instant createdAt;
}