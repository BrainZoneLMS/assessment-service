package com.brainzone.assessment.service;

import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse;

public interface QuestionCsvService {

    CsvQuestionUploadResponse uploadQuestionsCsv(UUID instructorId, MultipartFile file, UUID bankId);
}
