package com.brainzone.assessment.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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
public class SubmitQuizRequest {
    @NotEmpty(message = "Danh sách câu trả lời không được để trống")
    @Valid
    private List<SubmitAnswerItemRequest> answers;
}