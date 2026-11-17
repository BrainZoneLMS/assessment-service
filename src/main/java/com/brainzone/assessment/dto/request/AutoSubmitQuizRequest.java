package com.brainzone.assessment.dto.request;

import java.util.List;

import jakarta.validation.Valid;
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
public class AutoSubmitQuizRequest { 
    // Không bắt buộc @NotEmpty vì khi hết giờ học viên có thể chưa kịp tick câu nào 
    @Valid
    private List<SubmitAnswerItemRequest> answers;
}