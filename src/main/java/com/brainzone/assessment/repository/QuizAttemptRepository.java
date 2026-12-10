package com.brainzone.assessment.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;

import com.brainzone.assessment.entity.QuizAttempt;
import com.brainzone.assessment.enums.AttemptStatus;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {
    // Lấy toàn bộ lượt thi của học viên cho 1 bài quiz, sắp xếp theo lần thi giảm dần
    List<QuizAttempt> findByQuizIdAndStudentIdOrderByAttemptNumberDesc(UUID quizId, UUID studentId);

    // Tìm lượt thi đang làm dở
    Optional<QuizAttempt> findFirstByQuizIdAndStudentIdAndStatus(UUID quizId, UUID studentId, AttemptStatus status);

    // Đếm tổng số lượt thi
    long countByQuizIdAndStudentId(UUID quizId, UUID studentId);

    // Đếm số lượt thi đã kết thúc
    long countByQuizIdAndStudentIdAndStatusNot(UUID quizId, UUID studentId, AttemptStatus status);

    // Lấy danh sách lượt thi của học viên có hỗ trợ phân trang
    Page <QuizAttempt> findByQuizIdAndStudentId(
        UUID quizId, UUID studentId, Pageable pageable
    );

    // Tìm toàn bộ lượt thi thuộc danh sách các bài quiz của khóa học và đã kết thúc
    List<QuizAttempt> findByQuizIdInAndStatusIn(
        List<UUID> quizIds,
        Collection<AttemptStatus> statuses
    );

    // Timeout Sweeper: Quét tối đa 50 phiên IN_PROGRESS đã quá hạn (tận dụng partial index idx_quiz_attempts_timeout_sweeper)
    List<QuizAttempt> findTop50ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
        AttemptStatus status,
        Instant cutoff
    );
}