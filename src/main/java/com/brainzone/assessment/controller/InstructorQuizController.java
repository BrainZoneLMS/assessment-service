package com.brainzone.assessment.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.request.UpdateQuizRequest;
import com.brainzone.assessment.dto.response.InstructorQuizDetailResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.dto.response.QuizAnalyticsResponse;
import com.brainzone.assessment.service.QuizService;
import com.lms.common.context.UserContextHolder;
import com.lms.common.enums.ErrorCode;
import com.lms.common.enums.UserRole;
import com.lms.common.exception.ForbiddenException;
import com.lms.common.exception.UnauthorizedException;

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

    @PostMapping
    public ResponseEntity<QuizResponse> createQuiz(
            @Valid @RequestBody CreateQuizRequest request
    ) {
        UUID instructorId = requireInstructorId();

        log.info("Instructor {} creating quiz '{}'", instructorId, request.getTitle());
        QuizResponse response = quizService.createQuiz(instructorId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<PublishQuizResponse> publishQuiz(
            @PathVariable UUID id
    ) {
        UUID instructorId = requireInstructorId();
        log.info("Instructor {} publishing quiz {}", instructorId, id);
        PublishQuizResponse response = quizService.publishQuiz(instructorId, id);
        return ResponseEntity.ok(response);
    }

    /**
     * Xem chi tiết cấu hình và danh sách câu hỏi gán trong bài quiz
     */
    @GetMapping("/{id}")
    public ResponseEntity<InstructorQuizDetailResponse> getInstructorQuizDetail(
            @PathVariable UUID id
    ) {
        UUID instructorId = requireInstructorId();

        log.info("Instructor {} fetching quiz detail for quiz {}", instructorId, id);
        InstructorQuizDetailResponse response = quizService.getInstructorQuizDetail(instructorId, id);
        return ResponseEntity.ok(response);
    }

    /**
     * Cập nhật thông số bài quiz khi chưa đóng băng (DRAFT)
     */
    @PutMapping("/{id}")
    public ResponseEntity<QuizResponse> updateQuiz(
        @PathVariable UUID id,
        @Valid @RequestBody UpdateQuizRequest request
    ){
        UUID instructorId = requireInstructorId();
        
        log.info("Instructor {} updating quiz {}", instructorId, id);
        QuizResponse response = quizService.updateQuiz(instructorId, id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Xem báo cáo phổ điểm, tỷ lệ đạt và phân tích câu hỏi khó của một bài quiz
     */
    @GetMapping("/{id}/analytics")
    public ResponseEntity<QuizAnalyticsResponse> getQuizAnalytics(
        @PathVariable UUID id
    ) {
        UUID instructorId = requireInstructorId();

        log.info("Instructor {} fetching analytics for quiz {}", instructorId, id);
        QuizAnalyticsResponse response = quizService.getQuizAnalytics(instructorId, id);
        return ResponseEntity.ok(response);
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