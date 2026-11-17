package com.brainzone.assessment.service;

import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.response.PublishQuizResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.dto.request.SubmitQuizRequest;
import com.brainzone.assessment.dto.request.UpdateQuizRequest;
import com.brainzone.assessment.dto.response.SubmitQuizResponse;
import com.brainzone.assessment.dto.request.AutoSubmitQuizRequest;
import com.brainzone.assessment.dto.response.AutoSubmitQuizResponse;
import com.brainzone.assessment.dto.response.QuizAttemptsHistoryResponse;
import com.brainzone.assessment.dto.response.AttemptDetailResponse;
import com.brainzone.assessment.dto.response.QuizSummaryResponse;
import com.brainzone.assessment.dto.response.CourseAssessmentMetricsResponse;
import com.brainzone.assessment.dto.response.ChapterQuizzesResponse;
import com.brainzone.assessment.dto.response.InstructorQuizDetailResponse;
import com.brainzone.assessment.dto.response.QuizAnalyticsResponse;
import org.springframework.data.domain.Pageable;


public interface QuizService {
    QuizResponse createQuiz(UUID instructorId, CreateQuizRequest request);

    PublishQuizResponse publishQuiz(UUID instructorId, UUID quizId);

    QuizOverviewResponse getQuizOverview(UUID studentId, UUID quizId);

    StartQuizResponse startQuiz(UUID studentId, UUID quizId);

    SubmitQuizResponse submitQuiz(UUID studentId, UUID attemptId, SubmitQuizRequest request);

    AutoSubmitQuizResponse autoSubmitQuiz(UUID studentId, UUID attemptId, AutoSubmitQuizRequest request);

    QuizAttemptsHistoryResponse getQuizAttemptsHistory( 
        UUID studentId, UUID quizId, Pageable pageable
    );

    AttemptDetailResponse getAttemptDetail(UUID studentId, UUID attemptId);

    QuizSummaryResponse getQuizSummary(UUID quizId);

    CourseAssessmentMetricsResponse getCourseAssessmentMetrics(UUID courseId);

    ChapterQuizzesResponse getQuizzesByChapter(UUID chapterId);

    InstructorQuizDetailResponse getInstructorQuizDetail(UUID instructorId, UUID quizId);

    QuizResponse updateQuiz(UUID instructorId, UUID quizId, UpdateQuizRequest request);

    QuizAnalyticsResponse getQuizAnalytics(UUID instructorId, UUID quizId);
}