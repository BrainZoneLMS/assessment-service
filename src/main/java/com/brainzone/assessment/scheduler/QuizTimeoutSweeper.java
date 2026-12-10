package com.brainzone.assessment.scheduler;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

import com.brainzone.assessment.entity.Answer;
import com.brainzone.assessment.entity.OutboxEvent;
import com.brainzone.assessment.entity.Question;
import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.entity.QuizQuestion;
import com.brainzone.assessment.entity.StudentAnswer;
import com.brainzone.assessment.enums.AttemptStatus;
import com.brainzone.assessment.event.QuizSubmittedEventFactory;
import com.brainzone.assessment.repository.OutboxEventRepository;
import com.brainzone.assessment.repository.QuizAttemptRepository;
import com.brainzone.assessment.repository.QuizQuestionRepository;
import com.brainzone.assessment.repository.StudentAnswerRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Server-Side Timeout Sweeper (BR-QUIZ-01, DES-SRV-05 §4.1):
 * Quét định kỳ mỗi 10 giây các phiên thi IN_PROGRESS đã vượt quá expires_at + 15s (Grace Period),
 * tự động chấm các câu đã lưu, chuyển trạng thái sang TIMED_OUT và ghi sự kiện QUIZ_SUBMITTED vào outbox_events.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class QuizTimeoutSweeper {

    private static final long GRACE_PERIOD_SECONDS = 15L;

    private final QuizAttemptRepository quizAttemptRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final StudentAnswerRepository studentAnswerRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final QuizSubmittedEventFactory eventFactory;
    private final ObjectMapper objectMapper;
    private final TransactionOperations transactionOperations;

    @Scheduled(fixedDelay = 10000)
    public void sweepExpiredAttempts() {
        Instant cutoff = Instant.now().minusSeconds(GRACE_PERIOD_SECONDS);
        List<QuizAttempt> expiredAttempts = quizAttemptRepository
                .findTop50ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(AttemptStatus.IN_PROGRESS, cutoff);

        if (expiredAttempts.isEmpty()) {
            return;
        }

        log.info("Timeout Sweeper found {} expired IN_PROGRESS attempts (cutoff={})", expiredAttempts.size(), cutoff);
        for (QuizAttempt expired : expiredAttempts) {
            try {
                transactionOperations.executeWithoutResult(status -> finalizeTimedOutAttempt(expired.getId()));
            } catch (Exception ex) {
                log.error("Failed to auto-finalize expired attempt {}: {}", expired.getId(), ex.getMessage(), ex);
            }
        }
    }

    private void finalizeTimedOutAttempt(UUID attemptId) {
        QuizAttempt attempt = quizAttemptRepository.findById(attemptId).orElse(null);
        if (attempt == null || attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            return;
        }

        Quiz quiz = attempt.getQuiz();
        List<QuizQuestion> quizQuestions = quizQuestionRepository.findByQuizIdOrderByQuestionOrderAsc(quiz.getId());
        List<StudentAnswer> savedAnswers = studentAnswerRepository.findByAttemptId(attempt.getId());

        Map<UUID, StudentAnswer> savedByQuestionId = savedAnswers.stream()
                .collect(Collectors.toMap(
                        sa -> sa.getQuestion().getId(),
                        sa -> sa,
                        (existing, replacement) -> existing
                ));

        BigDecimal totalScore = BigDecimal.ZERO;
        BigDecimal maxScore = BigDecimal.ZERO;

        for (QuizQuestion qq : quizQuestions) {
            Question question = qq.getQuestion();
            BigDecimal points = qq.getPoints() != null ? qq.getPoints() : BigDecimal.ONE;
            maxScore = maxScore.add(points);

            StudentAnswer existingAnswer = savedByQuestionId.get(question.getId());
            List<UUID> selectedIds = existingAnswer != null
                    ? parseSelectedAnswerIds(existingAnswer.getSelectedAnswerIds())
                    : Collections.emptyList();

            List<UUID> correctIds = question.getAnswers().stream()
                    .filter(Answer::isCorrect)
                    .map(Answer::getId)
                    .toList();

            boolean isCorrect = !selectedIds.isEmpty()
                    && !correctIds.isEmpty()
                    && new HashSet<>(selectedIds).equals(new HashSet<>(correctIds));
            BigDecimal scoreEarned = isCorrect ? points : BigDecimal.ZERO;
            totalScore = totalScore.add(scoreEarned);

            if (existingAnswer != null) {
                existingAnswer.setIsCorrect(isCorrect);
                existingAnswer.setScoreEarned(scoreEarned);
                studentAnswerRepository.save(existingAnswer);
            } else {
                studentAnswerRepository.save(StudentAnswer.builder()
                        .attempt(attempt)
                        .question(question)
                        .selectedAnswerIds("[]")
                        .isCorrect(false)
                        .scoreEarned(BigDecimal.ZERO)
                        .build());
            }
        }

        BigDecimal scorePercent = maxScore.compareTo(BigDecimal.ZERO) > 0
                ? totalScore.multiply(BigDecimal.valueOf(100)).divide(maxScore, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        boolean passed = scorePercent.compareTo(quiz.getPassingScorePercent()) >= 0;

        BigDecimal previousBest = quizAttemptRepository
                .findByQuizIdAndStudentIdOrderByAttemptNumberDesc(quiz.getId(), attempt.getStudentId())
                .stream()
                .filter(a -> (a.getStatus() == AttemptStatus.GRADED || a.getStatus() == AttemptStatus.TIMED_OUT)
                        && !a.getId().equals(attempt.getId()))
                .map(QuizAttempt::getScorePercent)
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        BigDecimal bestScore = previousBest.max(scorePercent);
        boolean isBestScoreUpdated = scorePercent.compareTo(previousBest) > 0;
        Instant completedAt = attempt.getExpiresAt();

        attempt.setStatus(AttemptStatus.TIMED_OUT);
        attempt.setSubmittedAt(completedAt);
        attempt.setTotalScore(totalScore);
        attempt.setMaxScore(maxScore);
        attempt.setScorePercent(scorePercent);
        attempt.setPassed(passed);
        quizAttemptRepository.saveAndFlush(attempt);

        OutboxEvent outboxEvent = eventFactory.createOutboxEvent(
                attempt,
                quiz,
                scorePercent,
                maxScore,
                passed,
                bestScore,
                isBestScoreUpdated,
                true,
                completedAt
        );
        outboxEventRepository.save(outboxEvent);

        log.info("Timeout Sweeper finalized attempt {} -> TIMED_OUT (score={}%, passed={})",
                attempt.getId(), scorePercent, passed);
    }

    private List<UUID> parseSelectedAnswerIds(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<String> rawIds = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            if (rawIds == null) {
                return Collections.emptyList();
            }
            return rawIds.stream().map(UUID::fromString).toList();
        } catch (Exception e) {
            log.warn("Failed to parse selectedAnswerIds JSON '{}': {}", json, e.getMessage());
            return Collections.emptyList();
        }
    }
}
