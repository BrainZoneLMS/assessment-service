package com.brainzone.assessment.service;

import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.response.QuestionResponse;

public interface QuestionService {
    QuestionResponse createQuestion(UUID instructorId, CreateQuestionRequest request);
}