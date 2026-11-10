package com.brainzone.assessment.service;

import java.util.UUID;

import com.brainzone.assessment.dto.request.CreateQuestionBankRequest;
import com.brainzone.assessment.dto.response.QuestionBankResponse;

public interface QuestionBankService {
    QuestionBankResponse createQuestionBank(UUID instructorId, CreateQuestionBankRequest request);
}