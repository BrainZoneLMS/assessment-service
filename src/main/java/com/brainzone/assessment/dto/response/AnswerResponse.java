package com.brainzone.assessment.dto.response;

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
public class AnswerResponse {
    private UUID id;
    private String answerText;
    private boolean isCorrect;
    private Integer displayOrder;
}