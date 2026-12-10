package com.brainzone.assessment.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import com.brainzone.assessment.dto.request.CreateAnswerRequest;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse.CsvQuestionItem;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.exception.GlobalExceptionHandler;
import com.brainzone.assessment.service.QuestionCsvService;
import com.brainzone.assessment.service.QuestionService;
import com.lms.common.context.UserContext;
import com.lms.common.context.UserContextHolder;

@WebMvcTest(InstructorQuestionController.class)
@Import(GlobalExceptionHandler.class)
class InstructorQuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private QuestionService questionService;

    @MockBean
    private QuestionCsvService questionCsvService;

    private UUID instructorId;

    @BeforeEach
    void setUp() {
        instructorId = UUID.randomUUID();
        UserContextHolder.setContext(UserContext.builder()
                .userId(instructorId.toString())
                .roles(Set.of("ROLE_INSTRUCTOR"))
                .build());
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clearContext();
    }

    @Test
    void uploadQuestionsCsv_Returns200WithParsedQuestions() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.csv",
                "text/csv",
                "Module,Loại Câu Hỏi,Nội Dung Câu Hỏi,Điểm,Phương Án A,Phương Án B,Đáp Án Đúng\nM1,SINGLE_CHOICE,Q1,1.0,A1,B1,A\n".getBytes());

        CsvQuestionItem item = CsvQuestionItem.builder()
                .id("QB-CSV-2")
                .module("M1")
                .type("single")
                .questionText("Q1")
                .content("Q1")
                .questionType(QuestionType.SINGLE_CHOICE)
                .defaultPoints(BigDecimal.ONE)
                .points(BigDecimal.ONE)
                .answers(List.of(
                        CreateAnswerRequest.builder().answerText("A1").isCorrect(true).displayOrder(1).build(),
                        CreateAnswerRequest.builder().answerText("B1").isCorrect(false).displayOrder(2).build()))
                .rowNumber(2)
                .isValid(true)
                .build();

        when(questionCsvService.uploadQuestionsCsv(eq(instructorId), any(), isNull()))
                .thenReturn(CsvQuestionUploadResponse.builder()
                        .totalRows(1)
                        .validCount(1)
                        .invalidCount(0)
                        .savedCount(0)
                        .questions(List.of(item))
                        .errors(List.of())
                        .build());

        mockMvc.perform(multipart("/api/v1/instructor/questions/upload-csv").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validCount").value(1))
                .andExpect(jsonPath("$.questions[0].questionText").value("Q1"))
                .andExpect(jsonPath("$.questions[0].questionType").value("SINGLE_CHOICE"));
    }

    @Test
    void uploadQuestionsCsv_InvalidFile_Returns400ProblemDetail() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "bad.txt", "text/plain", "bad".getBytes());

        when(questionCsvService.uploadQuestionsCsv(eq(instructorId), any(), isNull()))
                .thenThrow(new AssessmentException("INVALID_CSV_FILE", HttpStatus.BAD_REQUEST, "Định dạng file không hỗ trợ", "Chỉ hỗ trợ .csv"));

        mockMvc.perform(multipart("/api/v1/instructor/questions/upload-csv").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CSV_FILE"));
    }

    @Test
    void uploadQuestionsCsv_WithoutContext_Returns401() throws Exception {
        UserContextHolder.clearContext();
        MockMultipartFile file = new MockMultipartFile("file", "sample.csv", "text/csv", "a,b\n1,2\n".getBytes());

        mockMvc.perform(multipart("/api/v1/instructor/questions/upload-csv").file(file))
                .andExpect(status().isUnauthorized());
    }
}
