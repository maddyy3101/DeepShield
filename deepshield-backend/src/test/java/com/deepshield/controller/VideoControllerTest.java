package com.deepshield.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

import com.deepshield.dto.ApiDtos.VideoResponse;
import com.deepshield.exception.Exceptions.MediaNotAnalysableException;
import org.springframework.mock.web.MockMultipartFile;
import java.time.Instant;
import java.util.UUID;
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

    @Test
    void uploadIncludesMediaType() throws Exception {
        var file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[] {1});
        var response = new VideoResponse(UUID.randomUUID(), "photo.jpg", "photo.jpg", 1, "hash",
                "UPLOADED", "PENDING", Instant.now(), "IMAGE");
        when(videoService.upload(any(), isNull(), anyString(), isNull())).thenReturn(response);
        mockMvc.perform(multipart("/api/videos/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaType").value("IMAGE"));
    }

    @Test
    void photoAnalysisReturnsInferenceDetail() throws Exception {
        UUID id = UUID.randomUUID();
        when(analysisService.analyze(eq(id), isNull(), anyString(), isNull(), anyString()))
                .thenThrow(new MediaNotAnalysableException("No face detected in the image"));
        mockMvc.perform(post("/api/videos/{id}/analyze", id))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("No face detected in the image"));
    }
    @Test
    void unknownApiRouteReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/videos/{id}/analysis/missing-route", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("API endpoint not found"));
    }
}
