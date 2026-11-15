package com.brainzone.assessment.service;

import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.request.UpdateQuestionRequest;
import com.brainzone.assessment.dto.response.QuestionResponse;

public interface QuestionService {
    QuestionResponse createQuestion(UUID instructorId, CreateQuestionRequest request);

    QuestionResponse updateQuestion(UUID instructorId, UUID questionId, UpdateQuestionRequest request);

    void deleteQuestion(UUID instructorId, UUID questionId);
}