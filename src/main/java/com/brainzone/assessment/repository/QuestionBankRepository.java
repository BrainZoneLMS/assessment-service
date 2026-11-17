package com.brainzone.assessment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.brainzone.assessment.entity.QuestionBank;

@Repository
public interface QuestionBankRepository extends JpaRepository<QuestionBank, UUID> {                                                                
                                                                                                                                                        
    // Tìm các ngân hàng câu hỏi của một giảng viên (bỏ qua những ngân hàng đã xóa mềm)                                                               
    List<QuestionBank> findByInstructorIdAndIsDeletedFalse(UUID instructorId);                                                                        
                                                                                                                                                        
    // Tìm chi tiết ngân hàng câu hỏi theo ID và chưa xóa                                                                                             
    Optional<QuestionBank> findByIdAndIsDeletedFalse(UUID id);       

    @Query("""
        SELECT qb FROM QuestionBank qb
        WHERE qb.instructorId = :instructorId
          AND qb.isDeleted = false
          AND (:keyword IS NULL OR :keyword = ''
               OR LOWER(qb.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(qb.description) LIKE LOWER(CONCAT('%', :keyword, '%')))
    """)
    Page<QuestionBank> searchByInstructor(
        @Param("instructorId") UUID instructorId,
        @Param("keyword") String keyword,
        Pageable pageable
    );
}