package com.brainzone.assessment.controller.internal;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.brainzone.assessment.dto.response.QuizSummaryResponse;
import com.brainzone.assessment.dto.response.ChapterQuizzesResponse;
import com.brainzone.assessment.dto.response.CourseAssessmentMetricsResponse;
import com.brainzone.assessment.service.QuizService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/internal/quizzes")
@RequiredArgsConstructor
@Slf4j
public class QuizInternalController {
    private final QuizService quizService;

    /**
     * Endpoint nội bộ phục vụ Course Service OpenFeign lấy tóm tắt đề thi dựng đề cương
     */
    @GetMapping("/{id}/summary")
    public ResponseEntity<QuizSummaryResponse> getQuizSummary(@PathVariable UUID id) {
        log.info("Internal request: fetching quiz summary for quizId={}", id);
        QuizSummaryResponse response = quizService.getQuizSummary(id);
        return ResponseEntity.ok(response);
    }

    /**
     * Endpoint nội bộ phục vụ Course Service BFF thống kê số liệu khảo thí khóa học
     */
    @GetMapping("/metrics/course/{courseId}")
    public ResponseEntity<CourseAssessmentMetricsResponse> getCourseAssessmentMetrics(
            @PathVariable UUID courseId
    ) {
        log.info("Internal request: fetching assessment metrics for courseId={}", courseId);
        var response = quizService.getCourseAssessmentMetrics(courseId);
        return ResponseEntity.ok(response);
    }

    /**
     * Endpoint nội bộ phục vụ Course Service OpenFeign lấy danh sách Quiz theo Chapter dựng đề cương
     */
    @GetMapping("/by-chapter/{chapterId}")
    public ResponseEntity<ChapterQuizzesResponse> getQuizzesByChapter(@PathVariable UUID chapterId) {
        log.info("Internal request: fetching quizzes for chapterId={}", chapterId);
        ChapterQuizzesResponse response = quizService.getQuizzesByChapter(chapterId);
        return ResponseEntity.ok(response);
    }
}
