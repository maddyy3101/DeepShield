package com.deepshield;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.deepshield.client.InferenceClient;
import com.deepshield.client.InferenceDtos.Response;
import com.deepshield.entity.AuditLog;
import com.deepshield.repository.AuditLogRepository;
import com.deepshield.repository.ReportRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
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
    @Autowired private AuditLogRepository audit;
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

    @Test
    void videoReportContainsFindingsAndVisualEvidence() throws Exception {
        String path = "heatmaps/" + UUID.randomUUID() + "/frame_";
        byte[] png = testImage();
        for (String number : List.of("0012", "0048", "0079")) {
            when(inference.fetchImage(path + number + ".png")).thenReturn(Optional.of(png));
        }
        when(inference.fetchOriginalImage(path + "0048.png")).thenReturn(Optional.of(png));
        var fixture = fixture("video.mp4", false, new Response("FAKE", 0.87,
                List.of(path + "0012.png", path + "0048.png", path + "0079.png"),
                List.of(12, 48, 79), Map.of("lighting", true),
                Map.of("framesAnalyzed", 100, "facesDetected", 70, "backboneSource", "dfdc-effnet-b7",
                        "binaryHeadSource", "dfdc-trained", "artifactScores", Map.of("lighting", 0.63),
                        "frameScores", Map.of("12", 0.62, "48", 0.912, "79", 0.8),
                        "headsUntrained", true, "largeArray", Collections.nCopies(21, 1)), "fixture-model"));
        var response = download(fixture);
        String text = checkReport(fixture, response, "FAKE");
        assertTrue(text.contains("Auxiliary indicators"));
        assertTrue(text.contains("LIGHTING") && text.contains("63.0%"));
        assertTrue(text.contains("Frame 48, score 91.2%"));
        assertTrue(text.indexOf("Frame 48, score") < text.indexOf("Frame 79, score"));
        assertTrue(text.contains("Original face crop") && text.contains("Grad-CAM overlay"));
        assertTrue(text.contains("Large entries omitted: 1"));
        assertEmbeddedImagesAreDownscaled(response.getContentAsByteArray());
        saveSample("video", response);
    }

    @Test
    void photoReportContainsFaceScoresAndWrapsUnicodeFileName() throws Exception {
        String filename = "தமிழ் हिन्दी Пример-" + "x".repeat(175) + "-end.png";
        String path = "heatmaps/" + UUID.randomUUID() + "/face_";
        when(inference.fetchImage(path + "0000.png")).thenReturn(Optional.of(testImage()));
        var fixture = fixture(filename, true, new Response("REAL", 0.87,
                List.of(path + "0000.png", path + "0001.png"), List.of(0, 1), Map.of("lighting", true),
                Map.of("facesAnalyzed", 2, "facesDetected", 2, "imageWidth", 800, "imageHeight", 400,
                        "inputSize", 224, "threshold", 0.5, "binaryHeadSource", "dfdc-trained",
                        "frameScores", Map.of("0", 0.13, "1", 0.08),
                        "faceBoxes", Map.of("0", List.of(5, 10, 20, 25))), "fixture-model"));
        var response = download(fixture);
        String text = checkReport(fixture, response, "REAL");
        assertTrue(text.contains("Face 1") && text.contains("Face 2"));
        assertTrue(text.contains("13.0%") && text.contains("[5, 10, 20, 25]"));
        assertTrue(text.contains("Пример-") && text.replaceAll("\\s", "").contains("x".repeat(175) + "-end.png"));
        assertTrue(text.contains("Image unavailable"));
        assertFalse(text.contains("Frame ") || text.contains("Auxiliary indicators") || text.contains("LIGHTING"));
        saveSample("photo", response);
    }

    @Test
    void missingMetadataAndVisualEvidenceRenderGracefully() throws Exception {
        var fixture = fixture("missing.mp4", false, new Response("INCONCLUSIVE", 0.87,
                null, null, null, null, null));
        String text = checkReport(fixture, download(fixture), "INCONCLUSIVE");
        assertTrue(text.contains("Technical parameters were not recorded for this analysis"));
        assertTrue(text.contains("No visual evidence was produced for this analysis."));
        assertTrue(text.matches(".*Duration\\s*Not recorded.*Frame rate\\s*Not recorded.*Resolution\\s*Not recorded.*Model version\\s*Not recorded.*"), text);
    }

    @Test
    void capsVisualEvidenceAndAuditHistory() throws Exception {
        String path = "heatmaps/" + UUID.randomUUID() + "/frame_";
        var numbers = java.util.stream.IntStream.rangeClosed(1, 9).boxed().toList();
        var paths = numbers.stream().map(number -> path + "000" + number + ".png").toList();
        var fixture = fixture("limits.mp4", false, new Response("FAKE", 0.87, paths, numbers,
                Map.of(), Map.of(), "fixture-model"));
        var events = java.util.stream.IntStream.range(0, 50).mapToObj(index -> {
            var event = new AuditLog();
            event.setResourceId(fixture.id().toString());
            event.setAction("DOWNLOAD_REPORT");
            event.setBrowser("Never included in PDF");
            event.setIpAddress("127.0.0.1");
            return event;
        }).toList();
        audit.saveAll(events);

        var response = download(fixture);
        String text = checkReport(fixture, response, "FAKE");
        assertEquals(8, text.split("Image unavailable", -1).length - 1);
        assertFalse(text.contains("Frame 9, score"));
        assertTrue(text.contains("Audit history truncated after the first 50 matching events."));
        assertFalse(text.contains("Never included in PDF"));
        assertTrue(response.getContentAsByteArray().length < 3 * 1024 * 1024);
    }

    private static void assertEmbeddedImagesAreDownscaled(byte[] bytes) throws Exception {
        var reader = new PdfReader(bytes);
        try {
            int images = 0;
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                var resources = reader.getPageN(page).getAsDict(PdfName.RESOURCES);
                var objects = resources.getAsDict(PdfName.XOBJECT);
                if (objects == null) continue;
                for (var key : objects.getKeys()) {
                    var stream = objects.getAsStream(key);
                    if (stream == null || !PdfName.IMAGE.equals(stream.getAsName(PdfName.SUBTYPE))) continue;
                    assertEquals(600, stream.getAsNumber(PdfName.WIDTH).intValue());
                    assertEquals(PdfName.DCTDECODE, stream.getAsName(PdfName.FILTER));
                    images++;
                }
            }
            assertTrue(images >= 3);
        } finally {
            reader.close();
        }
    }

    private String checkReport(Fixture fixture, MockHttpServletResponse response, String verdict) throws Exception {
        byte[] bytes = response.getContentAsByteArray();
        assertEquals("%PDF-", new String(bytes, 0, 5, StandardCharsets.US_ASCII));
        var reader = new PdfReader(bytes);
        try {
            int count = reader.getNumberOfPages();
            assertTrue(count >= 2);
            assertEquals("DeepShield", reader.getInfo().get("Author"));
            var extract = new PdfTextExtractor(reader);
            var text = new StringBuilder();
            for (int page = 1; page <= count; page++) {
                String content = extract.getTextFromPage(page);
                assertTrue(content.matches("(?s).*Page " + page + " of\\s*" + count + "(?![0-9]).*"), content);
                assertTrue(content.contains("Confidential: for authorised use only"), content);
                text.append(content).append(' ');
            }
            assertTrue(extract.getTextFromPage(count).contains("9. Integrity and review"));
            String whole = text.toString().replaceAll("\\s+", " ");
            assertTrue(whole.contains(verdict) && whole.contains("87.0%"));
            assertTrue(whole.contains(fixture.id().toString()));
            assertTrue(whole.contains(fixture.evidenceHash()));
            assertTrue(whole.contains("UPLOAD") && whole.contains("ANALYSIS") && whole.contains("Examiner"));
            assertFalse(whole.contains("null"), whole);
            return whole;
        } finally {
            reader.close();
        }
    }

    private static byte[] testImage() throws Exception {
        var image = new BufferedImage(640, 310, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(37, 85, 150));
            graphics.fillRect(0, 0, 640, 310);
            graphics.setColor(new Color(249, 126, 67));
            graphics.fillOval(240, 55, 160, 200);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static void saveSample(String name, MockHttpServletResponse response) throws Exception {
        Path build = Path.of(ReportIntegrationTest.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        Path samples = Files.createDirectories(build.resolve("report-samples"));
        Files.write(samples.resolve(name + ".pdf"), response.getContentAsByteArray());
    }

    private MockHttpServletResponse download(Fixture fixture) throws Exception {
        return mvc.perform(get("/api/reports/{id}/pdf", fixture.id()).header("Authorization", fixture.token())
                        .header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk()).andReturn().getResponse();
    }

    private Fixture fixture() throws Exception {
        return fixture("fixture.mp4", false, new Response("FAKE", 0.87,
                List.of(), List.of(), Map.of("lighting", true), Map.of(), "fixture-model"));
    }

    private Fixture fixture(String filename, boolean photo, Response response) throws Exception {
        if (photo) when(inference.analyzeImage(any(), any())).thenReturn(response);
        else when(inference.analyze(any(), any())).thenReturn(response);
        String token = register();
        var payload = new ByteArrayOutputStream();
        if (photo) payload.write(testImage());
        payload.write(UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
        var file = new MockMultipartFile("file", filename, photo ? "image/png" : "video/mp4", payload.toByteArray());
        var upload = mvc.perform(multipart("/api/videos/upload").file(file).header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse();
        var media = json.readTree(upload.getContentAsByteArray());
        String videoId = media.get("id").asText();
        var analysis = mvc.perform(post("/api/videos/{id}/analyze", videoId).header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new Fixture(UUID.fromString(json.readTree(analysis.getContentAsByteArray()).get("id").asText()), token,
                media.get("fileHash").asText());
    }

    private String register() throws Exception {
        var registration = json.writeValueAsString(Map.of("name", "Examiner", "email", UUID.randomUUID()
                + "@example.com", "password", "password123", "role", "ANALYST", "organization", "Example Lab"));
        var response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsByteArray()).at("/token/accessToken").asText();
    }

    private record Fixture(UUID id, String token, String evidenceHash) {}
}
