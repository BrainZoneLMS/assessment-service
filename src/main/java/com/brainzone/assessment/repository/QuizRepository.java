package com.brainzone.assessment.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.brainzone.assessment.entity.Quiz;
import com.brainzone.assessment.enums.QuizStatus;

@Repository
public interface QuizRepository extends JpaRepository<Quiz, UUID> {
    List<Quiz> findByCourseId(UUID courseId);
    List<Quiz> findByChapterId(UUID chapterId);
    List<Quiz> findByChapterIdAndStatus(UUID chapterId, QuizStatus status);
}