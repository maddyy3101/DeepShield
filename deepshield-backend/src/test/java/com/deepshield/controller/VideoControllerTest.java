package com.deepshield.controller;

import com.deepshield.client.InferenceClient;
import com.deepshield.client.InferenceDtos.Progress;
import com.deepshield.client.InferenceDtos.Response;
import com.deepshield.entity.Role;
import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import com.deepshield.exception.Exceptions.MediaNotAnalysableException;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import com.deepshield.repository.VideoRepository;
import com.deepshield.security.JwtService;
import com.deepshield.service.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:video-controller;MODE=PostgreSQL",
        "app.cors.allow-localhost=false", "app.cors.allowed-origins=https://app.example.com"})
@AutoConfigureMockMvc
class VideoControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private VideoRepository videos;
    @Autowired private JwtService jwt;
    @MockBean private InferenceClient inference;
    @MockBean private StorageService storage;

    @Test
    void otherInvestigatorCannotReadOrChangeCase() throws Exception {
        User owner = user(Role.RoleName.INVESTIGATOR);
        User other = user(Role.RoleName.INVESTIGATOR);
        UUID id = video(owner, Video.MediaType.IMAGE).getId();
        for (var request : List.of(get("/api/videos/{id}", id), get("/api/videos/{id}/analysis", id),
                post("/api/videos/{id}/analyze", id), delete("/api/videos/{id}", id),
                post("/api/videos/{id}/analysis/photo-metrics", id))) {
            mvc.perform(auth(request, other)).andExpect(status().isNotFound());
        }
        mvc.perform(auth(get("/api/videos"), other)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        verifyNoInteractions(inference, storage);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void ownerAndAdminCanReadAnalyzeAndDelete(boolean asAdmin) throws Exception {
        User owner = user(Role.RoleName.INVESTIGATOR);
        User actor = asAdmin ? user(Role.RoleName.ADMIN) : owner;
        UUID id = video(owner, Video.MediaType.VIDEO).getId();
        when(inference.analyze(any(), any())).thenReturn(new Response("REAL", .9, List.of(), List.of(),
                Map.of(), Map.of(), "test-model"));

        mvc.perform(auth(get("/api/videos/{id}", id), actor)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/videos/{id}/analyze", id), actor)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/videos/{id}/analysis", id), actor)).andExpect(status().isOk());
        mvc.perform(auth(delete("/api/videos/{id}", id), actor)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/videos/{id}", id), owner)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/videos/{id}/analysis", id), actor)).andExpect(status().isNotFound());
    }

    @Test
    void uploadIncludesMediaType() throws Exception {
        var file = new MockMultipartFile("file", "photo.jpg", "image/jpeg",
                new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff});
        when(storage.hash(any())).thenReturn(UUID.randomUUID().toString());
        when(storage.storeVideo(any(), any())).thenReturn("photo.jpg");
        mvc.perform(auth(multipart("/api/videos/upload").file(file), user(Role.RoleName.ANALYST)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mediaType").value("IMAGE"));
    }

    @Test
    void photoAnalysisReturnsInferenceDetail() throws Exception {
        User owner = user(Role.RoleName.ANALYST);
        UUID id = video(owner, Video.MediaType.IMAGE).getId();
        when(inference.analyzeImage(any(), any()))
                .thenThrow(new MediaNotAnalysableException("No face detected in the image"));
        mvc.perform(auth(post("/api/videos/{id}/analyze", id), owner))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("No face detected in the image"));
    }

    @Test
    void unknownApiRouteReturnsNotFound() throws Exception {
        mvc.perform(auth(post("/api/videos/{id}/analysis/missing-route", UUID.randomUUID()), user(Role.RoleName.ANALYST)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("API endpoint not found"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"Bearer garbage", "Bearer "})
    void missingOrInvalidAccessTokenReturnsJson401(String authorization) throws Exception {
        var request = get("/api/videos");
        if (authorization != null) request.header("Authorization", authorization);
        mvc.perform(request).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void inactiveAccountCannotUsePreviouslyIssuedToken() throws Exception {
        User analyst = user(Role.RoleName.ANALYST);
        var request = auth(get("/api/videos"), analyst);
        analyst.setStatus(User.Status.LOCKED);
        users.save(analyst);
        mvc.perform(request).andExpect(status().isUnauthorized());
    }

    @Test
    void analystReceivesJson403FromMethodSecurity() throws Exception {
        User analyst = user(Role.RoleName.ANALYST);
        UUID id = video(analyst, Video.MediaType.VIDEO).getId();
        mvc.perform(auth(delete("/api/videos/{id}", id), analyst)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"))
                .andExpect(jsonPath("$.timestamp").exists());
        verifyNoInteractions(storage);
    }

    @Test
    void corsWithLocalhostDisabledPermitsOnlyConfiguredOrigin() throws Exception {
        mvc.perform(options("/api/videos").header("Access-Control-Request-Method", "GET")
                .header("Origin", "http://localhost:9999"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        mvc.perform(options("/api/videos").header("Access-Control-Request-Method", "GET")
                .header("Origin", "https://app.example.com"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "https://app.example.com"));
    }

    @Test
    void progressIsScopedToTheCaseAndRequiresOwnership() throws Exception {
        User owner = user(Role.RoleName.INVESTIGATOR);
        User other = user(Role.RoleName.INVESTIGATOR);
        UUID caseId = video(owner, Video.MediaType.IMAGE).getId();
        String requestId = UUID.randomUUID().toString();
        mvc.perform(auth(get("/api/videos/{id}/progress", caseId).param("requestId", requestId), other))
                .andExpect(status().isNotFound());
        verifyNoInteractions(inference);

        when(inference.progress(caseId + "-" + requestId)).thenReturn(new Progress(51, "Analysing", null));
        mvc.perform(auth(get("/api/videos/{id}/progress", caseId).param("requestId", requestId), owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.percent").value(51));
    }

    private User user(Role.RoleName name) {
        var user = new User();
        user.setName("Test User");
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPassword("unused");
        user.setRole(roles.findByName(name).orElseGet(() -> roles.save(new Role(name))));
        return users.save(user);
    }

    private Video video(User owner, Video.MediaType type) {
        var video = new Video();
        video.setUploadedBy(owner);
        video.setVideoName("sample");
        video.setOriginalFileName("sample");
        video.setFilePath("sample");
        video.setFileHash(UUID.randomUUID().toString());
        video.setMediaType(type);
        return videos.save(video);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, User user) {
        return request.header("Authorization", "Bearer " + jwt.issue(user.getEmail(), user.getRole().getName().name()));
    }
}
