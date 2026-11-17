package com.brainzone.assessment.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.brainzone.assessment.entity.StudentAnswer;

@Repository
public interface StudentAnswerRepository extends JpaRepository<StudentAnswer, UUID> {
    List<StudentAnswer> findByAttemptId(UUID attemptId);

    // Tìm các câu trả lời thuộc danh sách các lượt thi
    List<StudentAnswer> findByAttemptIdIn(List<UUID> attemptIds);
}