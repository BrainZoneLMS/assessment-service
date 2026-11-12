package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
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
@Builder
public class ExamQuestionResponse {
    private UUID questionId;
    private String questionText;
    private QuestionType questionType;
    private BigDecimal points;
    private Integer displayOrder;
    private List<ExamAnswerResponse> answers;
}