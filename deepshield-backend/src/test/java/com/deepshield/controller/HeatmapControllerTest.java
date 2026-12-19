package com.deepshield.controller;

import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.Heatmap;
import com.deepshield.entity.Role;
import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.HeatmapRepository;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import com.deepshield.repository.VideoRepository;
import com.deepshield.security.JwtService;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:heatmap-controller;MODE=PostgreSQL")
@AutoConfigureMockMvc
class HeatmapControllerTest {
    private static final String IMAGE_URL = "/api/analysis/{analysisId}/heatmaps/{index}";
    @TempDir private static Path temp;
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private VideoRepository videos;
    @Autowired private AnalysisResultRepository results;
    @Autowired private HeatmapRepository heatmaps;
    @Autowired private JwtService jwt;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry properties) {
        properties.add("app.storage.heatmap-dir", () -> temp.resolve("heatmaps").toString());
    }

    @ParameterizedTest
    @EnumSource(Video.MediaType.class)
    void onlyOwnerAndAdminCanFetchEitherImageVariant(Video.MediaType type) throws Exception {
        User owner = user(Role.RoleName.ANALYST);
        User other = user(Role.RoleName.ANALYST);
        User admin = user(Role.RoleName.ADMIN);
        Video video = video(owner, type);
        var result = new AnalysisResult();
        result.setVideo(video);
        result.setPrediction(AnalysisResult.Prediction.REAL);
        result = results.save(result);
        String directory = UUID.randomUUID().toString();
        Path images = Files.createDirectories(temp.resolve("heatmaps").resolve(directory));
        String prefix = type == Video.MediaType.IMAGE ? "face" : "frame";
        Path outside = Files.writeString(temp.resolve(directory + ".png"), "outside");
        Files.createSymbolicLink(images.resolve(prefix + "_0009.png"), outside);
        saveHeatmap(result, 9, directory, prefix + "_0009.png");
        saveHeatmap(result, 2, directory, prefix + "_0002.png");
        Files.writeString(images.resolve(prefix + "_0002.png"), "overlay");
        Files.writeString(images.resolve(prefix + "_0002_original.png"), "original");
        UUID id = result.getId();

        mvc.perform(get(IMAGE_URL, id, 0)).andExpect(status().isUnauthorized());
        for (boolean original : new boolean[] {false, true}) {
            String variant = Boolean.toString(original);
            mvc.perform(get(IMAGE_URL, id, 0).param("original", variant).header("Authorization", bearer(other)))
                    .andExpect(status().isNotFound());
            for (User allowed : new User[] {owner, admin}) {
                mvc.perform(get(IMAGE_URL, id, 0).param("original", variant).header("Authorization", bearer(allowed)))
                        .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG))
                        .andExpect(content().string(original ? "original" : "overlay"))
                        .andExpect(header().string("Cache-Control", "no-store"));
            }
        }
        mvc.perform(get(IMAGE_URL, id, 1).header("Authorization", bearer(owner))).andExpect(status().isNotFound());
        mvc.perform(get(IMAGE_URL, id, 2).header("Authorization", bearer(owner))).andExpect(status().isNotFound());
        video.setStatus(Video.Status.DELETED);
        videos.save(video);
        mvc.perform(get(IMAGE_URL, id, 0).header("Authorization", bearer(admin))).andExpect(status().isNotFound());
    }

    private void saveHeatmap(AnalysisResult result, int frame, String directory, String name) {
        var image = new Heatmap();
        image.setAnalysisResult(result);
        image.setFrameNumber(frame);
        image.setImagePath("heatmaps/" + directory + "/" + name);
        heatmaps.save(image);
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
        video.setVideoName("sample");
        video.setOriginalFileName("sample");
        video.setFilePath("sample");
        video.setFileHash(UUID.randomUUID().toString());
        video.setMediaType(type);
        video.setUploadedBy(owner);
        return videos.save(video);
    }

    private String bearer(User user) {
        return "Bearer " + jwt.issue(user.getEmail(), user.getRole().getName().name());
    }
}
