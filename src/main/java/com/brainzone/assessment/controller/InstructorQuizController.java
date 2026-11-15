package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.request.UpdateQuizRequest;
import com.brainzone.assessment.dto.response.InstructorQuizDetailResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.dto.response.QuizAnalyticsResponse;
import com.brainzone.assessment.service.QuizService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.web.bind.annotation.PathVariable;
import com.brainzone.assessment.dto.response.PublishQuizResponse;

@RestController
@RequestMapping("/api/v1/instructor/quizzes")
@RequiredArgsConstructor
@Validated
@Slf4j
public class InstructorQuizController {
    private final QuizService quizService;
    private static final UUID DEFAULT_MOCK_INSTRUCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @PostMapping
    public ResponseEntity<QuizResponse> createQuiz(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @Valid @RequestBody CreateQuizRequest request
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader)
            : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("Instructor {} creating quiz '{}'", instructorId, request.getTitle());
        QuizResponse response = quizService.createQuiz(instructorId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<PublishQuizResponse> publishQuiz(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID id
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
                ? UUID.fromString(userIdHeader)
                : DEFAULT_MOCK_INSTRUCTOR_ID;
        log.info("Instructor {} publishing quiz {}", instructorId, id);
        PublishQuizResponse response = quizService.publishQuiz(instructorId, id);
        return ResponseEntity.ok(response);
    }

    /**
     * Xem chi tiết cấu hình và danh sách câu hỏi gán trong bài quiz
     */
    @GetMapping("/{id}")
    public ResponseEntity<InstructorQuizDetailResponse> getInstructorQuizDetail(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @PathVariable UUID id
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("Instructor {} fetching quiz detail for quiz {}", instructorId, id);
        InstructorQuizDetailResponse response = quizService.getInstructorQuizDetail(instructorId, id);
        return ResponseEntity.ok(response);
    }

    /**
     * Cập nhật thông số bài quiz khi chưa đóng băng (DRAFT)
     */
    @PutMapping("/{id}")
    public ResponseEntity<QuizResponse> updateQuiz(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @PathVariable UUID id,
        @Valid @RequestBody UpdateQuizRequest request
    ){
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_INSTRUCTOR_ID;
        
        log.info("Instructor {} updating quiz {}", instructorId, id);
        QuizResponse response = quizService.updateQuiz(instructorId, id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Xem báo cáo phổ điểm, tỷ lệ đạt và phân tích câu hỏi khó của một bài quiz
     */
    @GetMapping("/{id}/analytics")
    public ResponseEntity<QuizAnalyticsResponse> getQuizAnalytics(
        @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
        @PathVariable UUID id
    ) {
        UUID instructorId = (userIdHeader != null && !userIdHeader.isBlank())
            ? UUID.fromString(userIdHeader) : DEFAULT_MOCK_INSTRUCTOR_ID;

        log.info("Instructor {} fetching analytics for quiz {}", instructorId, id);
        QuizAnalyticsResponse response = quizService.getQuizAnalytics(instructorId, id);
        return ResponseEntity.ok(response);
    }
}