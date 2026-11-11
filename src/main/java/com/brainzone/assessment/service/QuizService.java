package com.brainzone.assessment.service;

import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateQuizRequest;
import com.brainzone.assessment.dto.response.QuizResponse;

public interface QuizService {
    QuizResponse createQuiz(UUID instructorId, CreateQuizRequest request);
}