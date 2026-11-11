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

import com.brainzone.assessment.dto.request.CreateQuestionRequest;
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
}