package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;

import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.service.QuizService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/quizzes")
@RequiredArgsConstructor
@Validated
@Slf4j
public class StudentQuizController {
    private final QuizService quizService;
    private static final UUID DEFAULT_MOCK_STUDENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    /**
     * Học viên xem thông tin tổng quan, điều kiện đạt và lượt thi còn lại
     */
    @GetMapping("/{id}/overview")
    public ResponseEntity<QuizOverviewResponse> getQuizOverview(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID id
    ) {
        UUID studentId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_STUDENT_ID;
        
        log.info("Student {} requesting overview for quiz {}", studentId, id);
        QuizOverviewResponse response = quizService.getQuizOverview(studentId, id);
        return ResponseEntity.ok(response);
    }

    /**
     * Bắt đầu làm bài thi - Check Feign API 10 & Xáo trộn đề thi Fisher-Yates
     */
    @PostMapping("/{id}/start")
    public ResponseEntity<StartQuizResponse> startQuiz(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID id
    ) {
        UUID studentId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_STUDENT_ID;
        log.info("Student {} starting quiz {}", studentId, id);
        StartQuizResponse response = quizService.startQuiz(studentId, id);
        return ResponseEntity.ok(response);
    }
}