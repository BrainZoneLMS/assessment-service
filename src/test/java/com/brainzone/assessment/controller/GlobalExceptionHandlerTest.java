package com.brainzone.assessment.controller;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

import com.brainzone.assessment.exception.GlobalExceptionHandler;
import com.brainzone.assessment.service.QuizService;
import com.lms.common.context.UserContext;
import com.lms.common.context.UserContextHolder;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentQuizController.class)
@Import(GlobalExceptionHandler.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private QuizService quizService;

    private UUID studentId;

    @BeforeEach
    void setUp() {
        studentId = UUID.randomUUID();
        UserContextHolder.setContext(UserContext.builder().userId(studentId.toString()).build());
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clearContext();
    }

    @Test
    @DisplayName("P0-4: DataIntegrityViolationException trên uq_quiz_attempts_active_student trả 409 ACTIVE_ATTEMPT_EXISTS chuẩn RFC 7807")
    void startQuiz_WhenActiveAttemptUniqueViolation_Returns409ActiveAttemptExists() throws Exception {
        UUID quizId = UUID.randomUUID();
        when(quizService.startQuiz(studentId, quizId))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint \"uq_quiz_attempts_active_student\""));

        mockMvc.perform(post("/api/v1/quizzes/{id}/start", quizId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACTIVE_ATTEMPT_EXISTS"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("P0-4: ObjectOptimisticLockingFailureException trả 409 CONCURRENT_CONFLICT chuẩn RFC 7807 thay vì 500")
    void startQuiz_WhenOptimisticLockFailure_Returns409Conflict() throws Exception {
        UUID quizId = UUID.randomUUID();
        when(quizService.startQuiz(studentId, quizId))
                .thenThrow(new ObjectOptimisticLockingFailureException("QuizAttempt", quizId));

        mockMvc.perform(post("/api/v1/quizzes/{id}/start", quizId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_CONFLICT"))
                .andExpect(jsonPath("$.status").value(409));
    }
}
