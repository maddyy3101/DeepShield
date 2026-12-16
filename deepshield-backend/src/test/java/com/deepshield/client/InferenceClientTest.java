package com.deepshield.client;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.deepshield.exception.Exceptions.AnalysisFailedException;
import com.deepshield.exception.Exceptions.MediaNotAnalysableException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class InferenceClientTest {
    @TempDir Path directory;
    private Path image;
    private InferenceClient client;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() throws IOException {
        image = Files.write(directory.resolve("photo.jpg"), new byte[] {1});
        var builder = RestClient.builder().baseUrl("http://localhost");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new InferenceClient(builder.build(), 2);
    }

    @Test
    void clientErrorIsNotRetriedAndKeepsDetail() {
        server.expect(requestTo("http://localhost/api/analyze-image"))
                .andExpect(header("X-Inference-Request-Id", "request"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"detail\":\"No face detected in the image\"}"));

        var error = assertThrows(MediaNotAnalysableException.class, () -> client.analyzeImage(image, "request"));
        assertEquals("No face detected in the image", error.getMessage());
        server.verify();
    }

    @Test
    void malformedErrorUsesFallback() {
        server.expect(requestTo("http://localhost/api/analyze-image"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("not JSON"));
        var error = assertThrows(MediaNotAnalysableException.class, () -> client.analyzeImage(image, "request"));
        assertEquals("Could not analyse the image", error.getMessage());
        server.verify();
    }

    @Test
    void serverAndConnectionErrorsAreRetried() {
        server.expect(ExpectedCount.twice(), requestTo("http://localhost/api/analyze-image"))
                .andRespond(withServerError());
        server.expect(requestTo("http://localhost/api/analyze-image"))
                .andRespond(request -> { throw new IOException("connection failed"); });

        assertThrows(AnalysisFailedException.class, () -> client.analyzeImage(image, "request"));
        server.verify();
    }
}
