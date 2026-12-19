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
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reports;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "app.rate-limit.sensitive-requests-per-minute=100"
})
@AutoConfigureMockMvc
class ReportIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ReportRepository reports;
    @Autowired private AuditLogRepository audit;
    @MockBean private InferenceClient inference;
    @TempDir static Path heatmaps;

    @DynamicPropertySource
    static void reportStorage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.heatmap-dir", () -> heatmaps.toString());
    }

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
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Video not found"));
        mvc.perform(get("/api/videos/{id}/analysis", id).header("Authorization", token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Video not found"));
        mvc.perform(get("/api/reports/{id}/pdf", id)).andExpect(status().isUnauthorized());
    }

    @Test
    void videoReportContainsFindingsAndVisualEvidence() throws Exception {
        String path = "heatmaps/" + UUID.randomUUID() + "/frame_";
        byte[] png = testImage();
        var numbers = List.of(12, 48, 79, 85, 99);
        var paths = numbers.stream().map(number -> path + String.format(Locale.ROOT, "%04d.png", number)).toList();
        for (String image : paths) {
            writeHeatmap(image, png);
            writeHeatmap(image.replace(".png", "_original.png"), png);
        }
        var fixture = fixture("video.mp4", false, new Response("FAKE", 0.87, paths,
                numbers, Map.of("lighting", true),
                Map.of("framesAnalyzed", 8, "facesDetected", 6, "backboneSource", "dfdc-effnet-b7",
                        "binaryHeadSource", "dfdc-trained", "artifactScores", Map.of("lighting", 0.63,
                                "fft", 0.4, "eyeBlink", 0.12345, "headPose", 0.302, "blending", 0.289),
                        "frameScores", Map.of("12", 0.62, "48", 0.912, "79", 0.8, "85", 0.7, "99", 0.65),
                        "modelSignal", 0.7634, "headsUntrained", true, "largeArray", Collections.nCopies(21, 1),
                        "extra", Map.of("enabled", true, "precision", 0.14489702880382538)), "fixture-model"));
        var response = download(fixture);
        String text = checkReport(fixture, response, "FAKE");
        assertTrue(text.contains("Verdict confidence: 87.0%"));
        assertTrue(text.contains("Mean score across all analysed frames: 76.3%"));
        assertTrue(text.indexOf("FAKE") < text.indexOf("Verdict confidence:"));
        assertTrue(text.contains("Highest-scoring frames (5 of 6 analysed)"));
        assertTrue(text.contains("The class with the higher probability (no separate threshold)"));
        assertTrue(text.contains("The attribution and temporal heads of the network are untrained and are not used to produce the verdict."));
        assertTrue(text.contains("Frame 48, score 91.2%"));
        assertTrue(text.indexOf("Frame 48, score") < text.indexOf("Frame 79, score"));
        assertTrue(text.contains("Original crop") && text.contains("Grad-CAM overlay"));
        assertFalse(text.contains("Image unavailable"));
        assertTrue(text.contains("Large entries omitted: 1"));
        String appendix = text.substring(text.indexOf("8. Appendix"), text.indexOf("9. Integrity"));
        assertTrue(appendix.matches(".*extra\\.enabled\\s*Yes.*"), appendix);
        assertTrue(appendix.matches(".*extra\\.precision\\s*0\\.1449.*"), appendix);
        assertTrue(appendix.matches(".*Brightness deviation\\s*0\\.63.*Frequency energy\\s*0\\.40.*Frame-score variability\\s*0\\.12.*Brightness variability\\s*0\\.30.*Blend of frequency and score variability\\s*0\\.29.*"), appendix);
        assertFalse(appendix.contains("{") || appendix.contains("=") || appendix.contains("artifactScores")
                || appendix.contains("modelSignal") || appendix.contains("headsUntrained"), appendix);
        var reader = new PdfReader(response.getContentAsByteArray());
        try {
            var extract = new PdfTextExtractor(reader);
            String visualPage = "";
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                String content = extract.getTextFromPage(page);
                if (content.contains("5. Visual evidence")) visualPage = content;
            }
            for (int number : numbers) assertTrue(visualPage.contains("Frame " + number + ", score"), visualPage);
        } finally {
            reader.close();
        }
        assertEmbeddedImagesAreDownscaled(response.getContentAsByteArray());
        saveSample("video", response);
    }

    @Test
    void photoReportContainsFaceScoresAndWrapsUnicodeFileName() throws Exception {
        String filename = "தமிழ் हिन्दी Пример-" + "x".repeat(175) + "-end.png";
        String path = "heatmaps/" + UUID.randomUUID() + "/face_";
        writeHeatmap(path + "0000.png", testImage());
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
        assertFalse(text.contains("Frame ") || text.contains("Supplementary image statistics"));
        assertTrue(text.matches(".*Decision threshold\\s*50\\.0%.*"));
        saveSample("photo", response);
    }

    @Test
    void missingMetadataAndVisualEvidenceRenderGracefully() throws Exception {
        var fixture = fixture("missing.mp4", false, new Response("INCONCLUSIVE", 0.87,
                null, null, null, null, null));
        String text = checkReport(fixture, download(fixture), "INCONCLUSIVE");
        assertTrue(text.contains("Technical parameters were not recorded for this analysis"));
        assertTrue(text.contains("No visual evidence was produced for this analysis."));
        assertTrue(text.matches(".*Media properties\\s*Not recorded.*Model version\\s*Not recorded.*"), text);
        assertFalse(text.contains("Duration") || text.contains("Frame rate") || text.contains("Resolution"));
    }

    @Test
    void usesInferredVideoPropertiesAndOmitsUnavailableFields() throws Exception {
        var full = fixture("properties.mp4", false, new Response("FAKE", 0.87, List.of(), List.of(), Map.of(),
                Map.of("videoInfo", Map.of("width", 640, "height", 480, "frameCount", 1,
                        "fps", 29.97, "durationSec", 0.0333667)), "fixture-model"));
        String populated = checkReport(full, download(full), "FAKE");
        assertTrue(populated.matches(".*Duration\\s*0\\.0334 s.*Frame rate\\s*29\\.97 fps.*Resolution\\s*640 × 480.*"), populated);
        assertTrue(populated.matches(".*Source frame count\\s*1.*"), populated);
        assertFalse(populated.contains("Media properties"));

        var partial = fixture("partial.mp4", false, new Response("FAKE", 0.87, List.of(), List.of(), Map.of(),
                Map.of("videoInfo", Map.of("width", 1920, "height", 1080)), "fixture-model"));
        String incomplete = checkReport(partial, download(partial), "FAKE");
        assertTrue(incomplete.matches(".*Resolution\\s*1920 × 1080.*"), incomplete);
        assertFalse(incomplete.contains("Duration") || incomplete.contains("Frame rate") || incomplete.contains("Media properties"));
    }

    @Test
    void warnsWhenVideoClassifierHeadWasUntrained() throws Exception {
        var fixture = fixture("untrained.mp4", false, new Response("FAKE", 0.87, List.of(), List.of(), Map.of(),
                Map.of("binaryHeadSource", "untrained", "headsUntrained", true, "modelSignal", 1.0), "fixture-model"));
        String text = checkReport(fixture, download(fixture), "FAKE");
        String warning = "The DFDC classifier head was not loaded; the verdict is not reliable.";
        assertTrue(text.indexOf(warning) < text.indexOf("Verdict confidence:"));
        assertTrue(text.lastIndexOf(warning) > text.indexOf("6. Methodology"));
        assertFalse(text.contains("using weights trained") || text.contains("are untrained and are not used"));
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
            event.setIpAddress(switch (index % 3) {
                case 0 -> "0:0:0:0:0:0:0:1";
                case 1 -> "127.0.0.1";
                default -> "192.0.2.12";
            });
            return event;
        }).toList();
        audit.saveAll(events);

        var response = download(fixture);
        String text = checkReport(fixture, response, "FAKE");
        assertEquals(8, text.split("Image unavailable", -1).length - 1);
        assertFalse(text.contains("Frame 9, score"));
        assertTrue(text.contains("Audit history truncated after the first 50 matching events."));
        assertFalse(text.contains("Never included in PDF"));
        assertTrue(text.contains("::1 (local)") && text.contains("127.0.0.1 (local)") && text.contains("192.0.2.12"));
        assertFalse(text.contains("0:0:0:0:0:0:0:1"));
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

    private static void writeHeatmap(String key, byte[] png) throws Exception {
        Path destination = heatmaps.resolve(key.substring("heatmaps/".length()));
        Files.createDirectories(destination.getParent());
        Files.write(destination, png);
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
                assertTrue(content.contains("Page " + page + " of " + count), content);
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
            String lower = whole.toLowerCase(Locale.ROOT);
            assertFalse(lower.contains("deterministic visual signal") || lower.contains("eye blink")
                    || lower.contains("head pose") || lower.matches(".*\\bdetected\\s+(yes|no)\\b.*"), whole);
            return whole;
        } finally {
            reader.close();
        }
    }

    private static byte[] testImage() throws Exception {
        var image = new BufferedImage(640, 640, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(37, 85, 150));
            graphics.fillRect(0, 0, 640, 640);
            graphics.setColor(new Color(249, 126, 67));
            graphics.fillOval(200, 170, 240, 300);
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
