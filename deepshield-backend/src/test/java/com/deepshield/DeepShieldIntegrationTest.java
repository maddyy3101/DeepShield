package com.deepshield;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepshield.client.InferenceClient;
import com.deepshield.client.InferenceDtos.Response;
import com.deepshield.entity.Role;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "app.rate-limit.sensitive-requests-per-minute=10")
@AutoConfigureMockMvc
class DeepShieldIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @MockBean private InferenceClient inferenceClient;

    @BeforeEach
    void stubInference() {
        if (roleRepository.findByName(Role.RoleName.INVESTIGATOR).isEmpty()) {
            roleRepository.save(new Role(Role.RoleName.INVESTIGATOR));
        }
        when(inferenceClient.analyze(any(), any())).thenReturn(new Response(
                "FAKE", 0.992, List.of("heatmaps/test/frame_0012.png"), List.of(12),
                Map.of("lighting", false, "blending", true, "eyeBlink", false, "headPose", false, "fft", true),
                Map.of("artifactScores", Map.of("lighting", 0.12, "blending", 0.82, "eyeBlink", 0.08,
                        "headPose", 0.04, "fft", 0.73), "frameScores", Map.of("12", 0.992)), "test-model"));
    }

    @Test
    void registerLoginUploadAndAnalyzeFlow() throws Exception {
        String registration = "{\"name\":\"Analyst\",\"email\":\"flow@example.com\","
                + "\"password\":\"password123\",\"role\":\"ANALYST\"}";
        String tokenResponse = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registration)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = new com.fasterxml.jackson.databind.ObjectMapper().readTree(tokenResponse)
                .get("token").get("accessToken").asText();
        MockMultipartFile file = new MockMultipartFile("file", "sample.mp4", "video/mp4", new byte[] {1, 2, 3});
        String uploadResponse = mockMvc.perform(multipart("/api/videos/upload").file(file)
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists()).andReturn().getResponse().getContentAsString();
        String videoId = new com.fasterxml.jackson.databind.ObjectMapper().readTree(uploadResponse).get("id").asText();

        mockMvc.perform(post("/api/videos/{id}/analyze", videoId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.prediction").value("FAKE"))
                .andExpect(jsonPath("$.artifacts[?(@.type == 'FACE_BLENDING')].confidence").value(0.82))
                .andExpect(jsonPath("$.heatmaps[0].frameNumber").value(12));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SUPERUSER"})
    void registrationRejectsUnsupportedRolesAndDoesNotSaveUser(String role) throws Exception {
        String email = "rejected-" + role.toLowerCase(java.util.Locale.ROOT) + "@example.com";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Test User","email":"%s","password":"password123","role":"%s"}
                        """.formatted(email, role)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid role"));
        assertFalse(userRepository.existsByEmailIgnoreCase(email));
    }

    @ParameterizedTest
    @CsvSource({"investigator,INVESTIGATOR,INVESTIGATOR", "analyst,ANALYST,ANALYST", "default,,INVESTIGATOR"})
    void registrationAcceptsPublicRoles(String account, String role, String expectedRole) throws Exception {
        var body = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode()
                .put("name", "Test User").put("email", account + "@example.com").put("password", "password123");
        if (role != null) {
            body.put("role", role);
        }
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value(expectedRole));
    }
}
