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
public class InstructorQuizQuestionItemResponse {
    private UUID id; // QuizQuestion id
    private UUID questionId;
    private String questionText;
    private QuestionType questionType;
    private Integer questionOrder;
    private BigDecimal points;
    private String explanation;
    private List<AnswerResponse> answers;
}