package com.brainzone.assessment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.brainzone.assessment.entity.Question;

@Repository
public interface QuestionRepository extends JpaRepository<Question, UUID> {
    // Tìm danh sách câu hỏi trong ngân hàng chưa bị xóa mềm
    List<Question> findByBankIdAndIsDeletedFalse(UUID bankId);

    // Tìm chi tiết câu hỏi theo ID và chưa bị xóa mềm
    Optional<Question> findByIdAndIsDeletedFalse(UUID id);

    // Đếm số câu hỏi còn hoạt động trong ngân hàng
    long countByBankIdAndIsDeletedFalse(UUID bankId);
}