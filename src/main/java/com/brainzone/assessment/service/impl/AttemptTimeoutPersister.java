package com.brainzone.assessment.service.impl;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.enums.AttemptStatus;
import com.brainzone.assessment.repository.QuizAttemptRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tách transaction độc lập (REQUIRES_NEW) để commit chắc chắn trạng thái TIMED_OUT xuống CSDL
 * ngay cả khi transaction gọi bên ngoài (submitQuiz) ném AssessmentException và rollback.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AttemptTimeoutPersister {

    private final QuizAttemptRepository quizAttemptRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markTimedOutInNewTransaction(UUID attemptId, Instant expiredAt) {
        quizAttemptRepository.findById(attemptId).ifPresent(attempt -> {
            if (attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
                attempt.setStatus(AttemptStatus.TIMED_OUT);
                attempt.setSubmittedAt(expiredAt);
                quizAttemptRepository.saveAndFlush(attempt);
                log.info("Committed TIMED_OUT status in independent transaction for attempt {}", attemptId);
            }
        });
    }
}
