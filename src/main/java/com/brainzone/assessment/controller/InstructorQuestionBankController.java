package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import com.brainzone.assessment.dto.request.CreateQuestionBankRequest;
import com.brainzone.assessment.dto.response.QuestionBankResponse;
import com.brainzone.assessment.dto.response.QuestionBankPageResponse;
import com.brainzone.assessment.dto.response.QuestionBankDetailResponse;
import com.brainzone.assessment.service.QuestionBankService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/instructor/question-banks")
@RequiredArgsConstructor
@Validated
@Slf4j
public class InstructorQuestionBankController {

    private final QuestionBankService questionBankService;
    private static final UUID DEFAULT_MOCK_INSTRUCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @PostMapping
    public ResponseEntity<QuestionBankResponse> createQuestionBank(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @Valid @RequestBody CreateQuestionBankRequest request
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader)
                : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("API 1: Instructor {} creating question bank '{}'", instructorId, request.getName());
        QuestionBankResponse response = questionBankService.createQuestionBank(instructorId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Lấy danh sách ngân hàng câu hỏi của giảng viên (có phân trang & tìm kiếm)
     */
    @GetMapping
    public ResponseEntity<QuestionBankPageResponse> getQuestionBanks(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @RequestParam(required = false) String keyword,
        @PageableDefault(page = 0, size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_INSTRUCTOR_ID;
        log.info("Instructor {} fetching question banks with keyword='{}'", instructorId, keyword);
        QuestionBankPageResponse response = questionBankService.getQuestionBanks(instructorId, keyword, pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * Xem chi tiết ngân hàng câu hỏi kèm danh mục câu hỏi thuộc ngân hàng
     */
    @GetMapping("/{bankId}")
    public ResponseEntity<QuestionBankDetailResponse> getQuestionBankDetail(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID bankId
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader)
                : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("Instructor {} fetching detail for question bank {}", instructorId, bankId);
        QuestionBankDetailResponse response = questionBankService.getQuestionBankDetail(instructorId, bankId);
        return ResponseEntity.ok(response);
    }
}
