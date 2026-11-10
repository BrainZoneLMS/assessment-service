package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.brainzone.assessment.dto.request.CreateQuestionBankRequest;
import com.brainzone.assessment.dto.response.QuestionBankResponse;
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
}
