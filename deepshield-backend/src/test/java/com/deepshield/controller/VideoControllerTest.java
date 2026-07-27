package com.deepshield.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepshield.service.AnalysisService;
import com.deepshield.service.VideoService;
import com.deepshield.security.JwtFilter;
import com.deepshield.security.RateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(VideoController.class)
@AutoConfigureMockMvc(addFilters = false)
class VideoControllerTest {
    @Autowired private MockMvc mockMvc;
    @MockBean private VideoService videoService;
    @MockBean private AnalysisService analysisService;
    @MockBean private JwtFilter jwtFilter;
    @MockBean private RateLimitFilter rateLimitFilter;

    @Test
    void videoListIsAccessibleThroughController() throws Exception {
        mockMvc.perform(get("/api/videos")).andExpect(status().isOk());
    }
}
