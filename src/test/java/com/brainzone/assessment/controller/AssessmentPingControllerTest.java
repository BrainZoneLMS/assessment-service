package com.brainzone.assessment.controller;

import com.brainzone.assessment.client.EnrollmentClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;     
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;  
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;    

@WebMvcTest(AssessmentPingController.class)
class AssessmentPingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EnrollmentClient enrollmentClient;

    @Test
    @DisplayName("GET /api/v1/assessments/ping - Phản hồi HTTP 200 và gọi Feign thành công")
    void ping_ShouldReturn200AndFeignResponse() throws Exception {
        when(enrollmentClient.ping()).thenReturn(ResponseEntity.ok(Map.of("status", "UP")));

        mockMvc.perform(get("/api/v1/assessments/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("assessment-service"))
                .andExpect(jsonPath("$.port").value(8084))
                .andExpect(jsonPath("$.status").value("UP"));
    }
}