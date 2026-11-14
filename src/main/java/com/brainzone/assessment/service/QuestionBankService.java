package com.brainzone.assessment.service;

import java.util.UUID;

import org.springframework.data.domain.Pageable;

import com.brainzone.assessment.dto.request.CreateQuestionBankRequest;
import com.brainzone.assessment.dto.response.QuestionBankResponse;
import com.brainzone.assessment.dto.response.QuestionBankPageResponse;
import com.brainzone.assessment.dto.response.QuestionBankDetailResponse;

public interface QuestionBankService {
    QuestionBankResponse createQuestionBank(UUID instructorId, CreateQuestionBankRequest request);

    QuestionBankPageResponse getQuestionBanks(UUID instructorId, String keyword, Pageable pageable);

    QuestionBankDetailResponse getQuestionBankDetail(UUID instructorId, UUID bankId);
}