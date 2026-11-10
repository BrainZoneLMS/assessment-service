package com.brainzone.assessment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.brainzone.assessment.entity.QuestionBank;

@Repository
public interface QuestionBankRepository extends JpaRepository<QuestionBank, UUID> {                                                                
                                                                                                                                                        
    // Tìm các ngân hàng câu hỏi của một giảng viên (bỏ qua những ngân hàng đã xóa mềm)                                                               
    List<QuestionBank> findByInstructorIdAndIsDeletedFalse(UUID instructorId);                                                                        
                                                                                                                                                        
    // Tìm chi tiết ngân hàng câu hỏi theo ID và chưa xóa                                                                                             
    Optional<QuestionBank> findByIdAndIsDeletedFalse(UUID id);                                                                                        
}