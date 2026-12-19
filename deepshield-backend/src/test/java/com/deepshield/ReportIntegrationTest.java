package com.deepshield;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.deepshield.client.InferenceClient;
import com.deepshield.client.InferenceDtos.Response;
import com.deepshield.repository.ReportRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:reports;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
class ReportIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ReportRepository reports;
    @MockBean private InferenceClient inference;

    @Test
    void returnsPdfWithStableBytesAndRegeneratesMissingOrCorruptFile() throws Exception {
        var fixture = fixture();
        var first = download(fixture);
        byte[] bytes = first.getContentAsByteArray();
        String hash = first.getHeader("X-Report-SHA256");
        assertEquals("%PDF-", new String(bytes, 0, 5, StandardCharsets.US_ASCII));
        assertEquals("application/pdf", first.getContentType());
        assertEquals(Integer.toString(bytes.length), first.getHeader("Content-Length"));
        assertEquals("no-store", first.getHeader("Cache-Control"));
        assertEquals("nosniff", first.getHeader("X-Content-Type-Options"));
        assertTrue(first.getHeader("Content-Disposition").matches(
                "attachment; filename=\"DeepShield-Report-" + fixture.id().toString().substring(0, 8) + "-[0-9]{8}\\.pdf\""));
        String exposed = first.getHeader("Access-Control-Expose-Headers");
        assertTrue(exposed.contains("Content-Disposition") && exposed.contains("X-Report-SHA256")
                && exposed.contains("Authorization"));
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)), hash);
        var second = download(fixture);
        assertArrayEquals(bytes, second.getContentAsByteArray());
        assertEquals(hash, second.getHeader("X-Report-SHA256"));

        Path path = Path.of(reports.findByAnalysisResultId(fixture.id()).orElseThrow().getFilePath());
        Files.delete(path);
        assertArrayEquals(download(fixture).getContentAsByteArray(), Files.readAllBytes(path));
        Files.writeString(path, "corrupt");
        assertArrayEquals(download(fixture).getContentAsByteArray(), Files.readAllBytes(path));
    }

    @Test
    void concurrentFirstDownloadsReturnTheSameReport() throws Exception {
        var fixture = fixture();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CyclicBarrier(2);
            Callable<MockHttpServletResponse> work = () -> {
                start.await(10, TimeUnit.SECONDS);
                return download(fixture);
            };
            var first = executor.submit(work);
            var second = executor.submit(work);
            var a = first.get(20, TimeUnit.SECONDS);
            var b = second.get(20, TimeUnit.SECONDS);
            assertArrayEquals(a.getContentAsByteArray(), b.getContentAsByteArray());
            assertEquals(a.getHeader("X-Report-SHA256"), b.getHeader("X-Report-SHA256"));
        }
    }

    @Test
    void unknownAndUnauthenticatedRequestsAreDistinguished() throws Exception {
        String token = register();
        UUID id = UUID.randomUUID();
        mvc.perform(get("/api/reports/{id}/pdf", id).header("Authorization", token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Analysis not found"));
        mvc.perform(get("/api/videos/{id}/analysis", id).header("Authorization", token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("No analysis found for this video"));
        mvc.perform(get("/api/reports/{id}/pdf", id)).andExpect(status().isForbidden());
    }

    private MockHttpServletResponse download(Fixture fixture) throws Exception {
        return mvc.perform(get("/api/reports/{id}/pdf", fixture.id()).header("Authorization", fixture.token())
                        .header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk()).andReturn().getResponse();
    }

    private Fixture fixture() throws Exception {
        when(inference.analyze(any(), any())).thenReturn(new Response("FAKE", 0.87,
                List.of(), List.of(), Map.of("lighting", true), Map.of(), "fixture-model"));
        String token = register();
        var file = new MockMultipartFile("file", "fixture.mp4", "video/mp4",
                UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
        var upload = mvc.perform(multipart("/api/videos/upload").file(file).header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse();
        String videoId = json.readTree(upload.getContentAsByteArray()).get("id").asText();
        var analysis = mvc.perform(post("/api/videos/{id}/analyze", videoId).header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new Fixture(UUID.fromString(json.readTree(analysis.getContentAsByteArray()).get("id").asText()), token);
    }

    private String register() throws Exception {
        var registration = json.writeValueAsString(Map.of("name", "Examiner", "email", UUID.randomUUID()
                + "@example.com", "password", "password123", "role", "ANALYST", "organization", "Example Lab"));
        var response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsByteArray()).at("/token/accessToken").asText();
    }

    private record Fixture(UUID id, String token) {}
}
