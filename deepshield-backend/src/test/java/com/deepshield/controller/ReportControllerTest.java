package com.deepshield.controller;

import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Role;
import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.ReportRepository;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import com.deepshield.repository.VideoRepository;
import com.deepshield.security.JwtService;
import com.deepshield.service.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:report-controller;MODE=PostgreSQL")
@AutoConfigureMockMvc
class ReportControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private VideoRepository videos;
    @Autowired private AnalysisResultRepository results;
    @Autowired private ReportRepository reports;
    @Autowired private JwtService jwt;
    @MockBean private StorageService storage;
    @TempDir private Path temp;

    @Test
    void onlyOwnerAndAdminCanDownloadReportEvenWithExistingFile() throws Exception {
        User owner = user(Role.RoleName.ANALYST);
        User other = user(Role.RoleName.ANALYST);
        User admin = user(Role.RoleName.ADMIN);
        var video = new Video();
        video.setUploadedBy(owner);
        video.setVideoName("photo");
        video.setOriginalFileName("photo.jpg");
        video.setFilePath("photo.jpg");
        video.setFileHash("hash");
        video.setMediaType(Video.MediaType.IMAGE);
        video = videos.save(video);
        var result = new AnalysisResult();
        result.setVideo(video);
        result.setPrediction(AnalysisResult.Prediction.REAL);
        result.setProcessingTime(1L);
        UUID id = results.save(result).getId();
        Path cached = temp.resolve("investigation-" + id + ".pdf");
        when(storage.reportFile(id)).thenReturn(cached);

        mvc.perform(get("/api/reports/{id}/pdf", id).header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
        verifyNoInteractions(storage);
        assertFalse(Files.exists(cached));
        assertFalse(reports.findByAnalysisResultId(id).isPresent());
        byte[] generated = mvc.perform(get("/api/reports/{id}/pdf", id).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertEquals(cached.toString(), reports.findByAnalysisResultId(id).orElseThrow().getFilePath());
        mvc.perform(get("/api/reports/{id}/pdf", id).header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/reports/{id}/pdf", id).header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(generated));
        video.setStatus(Video.Status.DELETED);
        videos.save(video);
        mvc.perform(get("/api/reports/{id}/pdf", id).header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
    }

    private User user(Role.RoleName name) {
        var user = new User();
        user.setName("Test User");
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPassword("unused");
        user.setRole(roles.findByName(name).orElseGet(() -> roles.save(new Role(name))));
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwt.issue(user.getEmail(), user.getRole().getName().name());
    }
}
