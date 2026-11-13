package com.brainzone.assessment.service;

import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.response.PublishQuizResponse;
import com.brainzone.assessment.dto.response.QuizResponse;
import com.brainzone.assessment.dto.response.QuizOverviewResponse;
import com.brainzone.assessment.dto.response.StartQuizResponse;
import com.brainzone.assessment.dto.request.SubmitQuizRequest;
import com.brainzone.assessment.dto.response.SubmitQuizResponse;

public interface QuizService {
    QuizResponse createQuiz(UUID instructorId, CreateQuizRequest request);

    PublishQuizResponse publishQuiz(UUID instructorId, UUID quizId);

    QuizOverviewResponse getQuizOverview(UUID studentId, UUID quizId);

    StartQuizResponse startQuiz(UUID studentId, UUID quizId);

    SubmitQuizResponse submitQuiz(UUID studentId, UUID attemptId, SubmitQuizRequest request);
}