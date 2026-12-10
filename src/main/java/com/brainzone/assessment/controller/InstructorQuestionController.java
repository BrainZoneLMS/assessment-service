package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.request.UpdateQuestionRequest;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.service.QuestionCsvService;
import com.brainzone.assessment.service.QuestionService;
import com.lms.common.context.UserContextHolder;
import com.lms.common.enums.ErrorCode;
import com.lms.common.enums.UserRole;
import com.lms.common.exception.ForbiddenException;
import com.lms.common.exception.UnauthorizedException;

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
    private final QuestionCsvService questionCsvService;

    @PostMapping(value = "/upload-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvQuestionUploadResponse> uploadQuestionsCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "bankId", required = false) UUID bankId
    ) {
        UUID instructorId = requireInstructorId();
        log.info("Instructor {} uploading question CSV '{}' (bankId={})", instructorId, file.getOriginalFilename(), bankId);
        CsvQuestionUploadResponse response = questionCsvService.uploadQuestionsCsv(instructorId, file, bankId);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<QuestionResponse> createQuestion(
            @Valid @RequestBody CreateQuestionRequest request
    ) {
        UUID instructorId = requireInstructorId();
        log.info("Instructor {} creating question in bank {}", instructorId, request.getBankId());
        QuestionResponse response = questionService.createQuestion(instructorId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Cập nhật nội dung câu hỏi, phương án và giải thích đáp án
     */
    @PutMapping("/{id}")
    public ResponseEntity<QuestionResponse> updateQuestion(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateQuestionRequest request
    ) {
        UUID instructorId = requireInstructorId();

        log.info("Instructor {} updating question {}", instructorId, id);
        QuestionResponse response = questionService.updateQuestion(instructorId, id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Xóa mềm câu hỏi khỏi ngân hàng câu hỏi
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteQuestion(
        @PathVariable UUID id
    ) {
        UUID instructorId = requireInstructorId();

        log.info("API 17: Instructor {} deleting question {}", instructorId, id);
        questionService.deleteQuestion(instructorId, id);
        return ResponseEntity.noContent().build();
    }

    private UUID requireInstructorId() {
        UUID userId = UserContextHolder.getUserIdAsUuid();
        if (userId == null) {
            throw new UnauthorizedException(ErrorCode.UNAUTHORIZED, "Yêu cầu đăng nhập");
        }
        if (!UserContextHolder.hasRole(UserRole.ROLE_INSTRUCTOR)) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN, "Chỉ giảng viên mới có quyền truy cập");
        }
        return userId;
    }
}