package com.brainzone.assessment.dto.request;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class CreateQuizRequest {
    @NotNull(message = "Mã khóa học không được để trống")
    private UUID courseId;

    @NotNull(message = "Mã chương mục không được để trống")
    private UUID chapterId;

    @NotBlank(message = "Tiêu đề bài thi không được để trống")
    @Size(max = 255, message = "Tiêu đề không được vượt quá 255 ký tự")
    private String title;

    private String description;

    @NotNull(message = "Thời lượng làm bài không được để trống")
    @Min(value = 1, message = "Thời lượng làm bài tối thiểu là 1 phút")
    @Builder.Default
    private Integer durationMinutes = 15;

    @NotNull(message = "Ngưỡng điểm đạt không được để trống")
    @DecimalMin(value = "0.00", message = "Ngưỡng điểm đạt tối thiểu là 0.00%")
    @DecimalMax(value = "100.00", message = "Ngưỡng điểm đạt tối đa là 100.00%")
    @Builder.Default
    private BigDecimal passingScorePercent = BigDecimal.valueOf(70.00);

    @NotNull(message = "Số lượt làm lại tối đa không được để trống")
    @Min(value = 0, message = "Số lượt làm lại không được âm")
    @Builder.Default
    private Integer maxRetakes = 3;

    @Valid
    private List<QuestionAssignmentRequest> questionAssignments;
}