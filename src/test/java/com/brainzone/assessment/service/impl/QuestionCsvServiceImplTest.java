package com.brainzone.assessment.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.service.QuestionService;

@ExtendWith(MockitoExtension.class)
class QuestionCsvServiceImplTest {

    @Mock
    private QuestionService questionService;

    @InjectMocks
    private QuestionCsvServiceImpl questionCsvService;

    @Test
    void uploadQuestionsCsv_ValidTemplate_ParsesAllQuestionTypes() {
        String csv = "\uFEFFModule,Loại Câu Hỏi,Nội Dung Câu Hỏi,Điểm,Phương Án A,Phương Án B,Phương Án C,Phương Án D,Đáp Án Đúng,Giải Thích,Độ Khó\r\n"
                + "Module 1,SINGLE_CHOICE,\"Aggregate Root, DDD giữ vai trò gì?\",1.0,\"Bảo đảm invariants\",\"Kết nối CSDL\",\"Phát event\",\"Phân quyền\",A,\"Kiểm soát truy cập\",medium\r\n"
                + "Module 1,TRUE_FALSE,\"Bounded Context có ngôn ngữ riêng?\",1.0,\"Đúng\",\"Sai\",\"\",\"\",A,\"Ubiquitous Language\",easy\r\n"
                + "Module 2,MULTIPLE_CHOICE,\"Ưu điểm Outbox là gì?\",2.0,\"At-least-once\",\"Tránh Dual Write\",\"Tự sửa mạng\",\"Giảm I/O\",A;B,\"Đảm bảo tin cậy\",hard\r\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "questions.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        UUID instructorId = UUID.randomUUID();
        CsvQuestionUploadResponse result = questionCsvService.uploadQuestionsCsv(instructorId, file, null);

        assertThat(result.getTotalRows()).isEqualTo(3);
        assertThat(result.getValidCount()).isEqualTo(3);
        assertThat(result.getInvalidCount()).isZero();
        assertThat(result.getSavedCount()).isZero();
        assertThat(result.getQuestions()).hasSize(3);

        assertThat(result.getQuestions().get(0).getQuestionText()).isEqualTo("Aggregate Root, DDD giữ vai trò gì?");
        assertThat(result.getQuestions().get(0).getQuestionType()).isEqualTo(QuestionType.SINGLE_CHOICE);
        assertThat(result.getQuestions().get(0).getAnswers()).hasSize(4);
        assertThat(result.getQuestions().get(0).getAnswers().get(0).getIsCorrect()).isTrue();

        assertThat(result.getQuestions().get(1).getQuestionType()).isEqualTo(QuestionType.TRUE_FALSE);
        assertThat(result.getQuestions().get(1).getAnswers()).hasSize(2);

        assertThat(result.getQuestions().get(2).getQuestionType()).isEqualTo(QuestionType.MULTIPLE_CHOICE);
        assertThat(result.getQuestions().get(2).getAnswers().stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count()).isEqualTo(2);

        verify(questionService, never()).createQuestion(any(), any());
    }

    @Test
    void uploadQuestionsCsv_WithBankId_PersistsQuestions() {
        String csv = "Module,Loại Câu Hỏi,Nội Dung Câu Hỏi,Điểm,Phương Án A,Phương Án B,Đáp Án Đúng\n"
                + "Module 1,SINGLE_CHOICE,\"Câu hỏi 1\",1.0,\"Đáp án A\",\"Đáp án B\",B\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "questions.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        UUID instructorId = UUID.randomUUID();
        UUID bankId = UUID.randomUUID();
        UUID savedQuestionId = UUID.randomUUID();
        when(questionService.createQuestion(eq(instructorId), any()))
                .thenReturn(QuestionResponse.builder().id(savedQuestionId).bankId(bankId).build());

        CsvQuestionUploadResponse result = questionCsvService.uploadQuestionsCsv(instructorId, file, bankId);

        assertThat(result.getSavedCount()).isEqualTo(1);
        assertThat(result.getQuestions().get(0).getId()).isEqualTo(savedQuestionId.toString());
        verify(questionService).createQuestion(eq(instructorId), any());
    }

    @Test
    void uploadQuestionsCsv_EmptyOrNonCsvFile_ThrowsAssessmentException() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);

        assertThatThrownBy(() -> questionCsvService.uploadQuestionsCsv(UUID.randomUUID(), emptyFile, null))
                .isInstanceOf(AssessmentException.class);
    }
}
