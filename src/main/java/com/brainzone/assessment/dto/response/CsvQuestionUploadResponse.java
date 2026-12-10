package com.brainzone.assessment.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateAnswerRequest;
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
public class CsvQuestionUploadResponse {

    private int totalRows;
    private int validCount;
    private int invalidCount;
    private int savedCount;
    private List<CsvQuestionItem> questions;
    private List<CsvRowError> errors;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CsvQuestionItem {
        private String id;
        private UUID bankId;
        private String module;
        private String type;
        private String difficulty;
        private BigDecimal points;
        private BigDecimal defaultPoints;
        private String content;
        private String questionText;
        private QuestionType questionType;
        private List<CsvOptionItem> options;
        private List<CreateAnswerRequest> answers;
        private String explanation;
        private int rowNumber;
        private boolean isValid;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CsvOptionItem {
        private String text;
        private boolean isCorrect;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CsvRowError {
        private int rowNumber;
        private List<String> messages;
    }
}
