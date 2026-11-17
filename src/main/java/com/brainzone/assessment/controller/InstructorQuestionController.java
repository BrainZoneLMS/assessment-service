package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.request.UpdateQuestionRequest;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.service.QuestionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/instructor/questions")
@RequiredArgsConstructor
@Validated
@Slf4j
public class InstructorQuestionController {
    private final QuestionService questionService;
    private static final UUID DEFAULT_MOCK_INSTRUCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @PostMapping
    public ResponseEntity<QuestionResponse> createQuestion(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @Valid @RequestBody CreateQuestionRequest request
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader)
                : DEFAULT_MOCK_INSTRUCTOR_ID;
        log.info("Instructor {} creating question in bank {}", instructorId, request.getBankId());
        QuestionResponse response = questionService.createQuestion(instructorId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Cập nhật nội dung câu hỏi, phương án và giải thích đáp án
     */
    @PutMapping("/{id}")
    public ResponseEntity<QuestionResponse> updateQuestion(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateQuestionRequest request
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader)
                : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("Instructor {} updating question {}", instructorId, id);
        QuestionResponse response = questionService.updateQuestion(instructorId, id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Xóa mềm câu hỏi khỏi ngân hàng câu hỏi
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteQuestion(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @PathVariable UUID id
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("API 17: Instructor {} deleting question {}", instructorId, id);
        questionService.deleteQuestion(instructorId, id);
        return ResponseEntity.noContent().build();
    }
}