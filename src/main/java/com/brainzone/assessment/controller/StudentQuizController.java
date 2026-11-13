package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.dto.response.SubmitQuizResponse;
import com.brainzone.assessment.dto.request.SubmitQuizRequest;
import com.brainzone.assessment.dto.response.AutoSubmitQuizResponse;
import com.brainzone.assessment.dto.response.QuizAttemptsHistoryResponse;
import com.brainzone.assessment.dto.response.AttemptDetailResponse;
import com.brainzone.assessment.dto.request.AutoSubmitQuizRequest;
import com.brainzone.assessment.service.QuizService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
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

    /**
     * Học viên nộp bài thi - Chấm điểm tức thì & Ghi Transactional Outbox
     */
    @PostMapping("/attempts/{attemptId}/submit")
    public ResponseEntity<SubmitQuizResponse> submitQuiz(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @PathVariable UUID attemptId,
        @Valid @RequestBody SubmitQuizRequest request
    ) {
        UUID studentId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_STUDENT_ID;
        log.info("Student {} submitting attempt {}", studentId, attemptId);
        SubmitQuizResponse response = quizService.submitQuiz(studentId, attemptId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Tự động thu bài khi hết giờ
     */
    @PostMapping("/attempts/{attemptId}/auto-submit")
    public ResponseEntity<AutoSubmitQuizResponse> autoSubmitQuiz(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID attemptId,
            @RequestBody(required = false) AutoSubmitQuizRequest request
    ) {
        UUID studentId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_STUDENT_ID;

        log.info("Auto-submitting attempt {} for student {}", attemptId, studentId);
        AutoSubmitQuizResponse response = quizService.autoSubmitQuiz(studentId, attemptId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Lấy danh sách lịch sử các lần thi của học viên (kèm phân trang)
    */
    @GetMapping("/{id}/attempts")
    public ResponseEntity<QuizAttemptsHistoryResponse> getQuizAttemptsHistory(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @PathVariable UUID id,
        @PageableDefault(page = 0, size = 20, sort = "attemptNumber", 
            direction =  org.springframework.data.domain.Sort.Direction.DESC) Pageable pageable 
    ) {
        UUID studentId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_STUDENT_ID;

        log.info("API 9: Student {} requesting attempt history for quiz {}", studentId, id);
        QuizAttemptsHistoryResponse response = quizService.getQuizAttemptsHistory(studentId, id, pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * Xem chi tiết kết quả và lời giải bài thi (sau khi đã nộp)
     */
    @GetMapping("/attempts/{attemptId}")
    public ResponseEntity<AttemptDetailResponse> getAttemptDetail(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @PathVariable UUID attemptId
    ) {
        UUID studentId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_STUDENT_ID;
        log.info("API 10: Student {} requesting attempt details for attempt {}", studentId, attemptId);
        AttemptDetailResponse response = quizService.getAttemptDetail(studentId, attemptId);
        return ResponseEntity.ok(response);
    }
}