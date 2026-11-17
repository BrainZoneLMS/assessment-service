package com.brainzone.assessment.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.brainzone.assessment.entity.QuizQuestion;

@Repository
public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, UUID> {
    List<QuizQuestion> findByQuizIdOrderByQuestionOrderAsc(UUID quizId);
    long countByQuizId(UUID quizId);

    // Tìm các liên kết bài thi của một câu hỏi
    List<QuizQuestion> findByQuestionId(UUID questionId);

    void deleteByQuizId(UUID quizId);
}