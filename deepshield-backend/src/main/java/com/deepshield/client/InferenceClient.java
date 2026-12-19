package com.deepshield.client;

import com.deepshield.client.InferenceDtos.PhotoMeasurements;
import com.deepshield.client.InferenceDtos.Progress;
import com.deepshield.client.InferenceDtos.Response;
import com.deepshield.exception.Exceptions.AnalysisFailedException;
import com.deepshield.exception.Exceptions.MediaNotAnalysableException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.util.*;
import java.nio.file.*;
import java.util.UUID;

@Component
@Slf4j
public class InferenceClient {
    private final RestClient client;
    private final int retries;
    private final ObjectMapper json = new ObjectMapper();

    @Autowired
    public InferenceClient(@Value("${app.inference.base-url}") String url,
            @Value("${app.inference.retries}") int retries, @Value("${app.inference.api-key:}") String key) {
        this(restClientBuilder(url), retries, key);
    }

    InferenceClient(RestClient.Builder builder, int retries, String key) {
        if (key.isEmpty()) {
            log.warn("INFERENCE_API_KEY is unset. Backend inference requests will be sent without an internal key.");
        } else {
            builder.defaultHeader("X-Internal-Key", key);
        }
        this.client = builder.build();
        this.retries = retries;
    }

    private static RestClient.Builder restClientBuilder(String url) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(300_000);
        return RestClient.builder().baseUrl(url).requestFactory(requestFactory);
    }

    public Progress progress(String requestId) {
        try {
            return client.get().uri("/api/progress/{id}", requestId).retrieve().body(Progress.class);
        } catch (RestClientException e) {
            throw new AnalysisFailedException("Inference service unavailable", e);
        }
    }

    public Response analyze(Path path, String requestId) {
        RuntimeException last = null;
        for (int i = 0; i <= retries; i++)
            try {
                var body = new LinkedMultiValueMap<String, Object>();
                body.add("videoFile", new FileSystemResource(path));
                return client.post().uri("/api/analyze").header("X-Inference-Request-Id", requestId).contentType(MediaType.MULTIPART_FORM_DATA).body(body)
                        .retrieve().body(Response.class);
            } catch (RestClientException e) {
                last = e;
            }
        throw new AnalysisFailedException("Inference service unavailable", last);
    }

    public Response analyzeImage(Path path, String requestId) {
        return postImage(path, requestId, "/api/analyze-image", Response.class);
    }

    public PhotoMeasurements measurePhoto(Path path) {
        return postImage(path, UUID.randomUUID().toString(), "/api/image-metrics", PhotoMeasurements.class);
    }

    private <T> T postImage(Path path, String requestId, String endpoint, Class<T> responseType) {
        RuntimeException last = null;
        var body = new LinkedMultiValueMap<String, Object>();
        body.add("imageFile", new FileSystemResource(path));
        for (int i = 0; i <= retries; i++) {
            try {
                return client.post().uri(endpoint).header("X-Inference-Request-Id", requestId)
                        .contentType(MediaType.MULTIPART_FORM_DATA).body(body).retrieve().body(responseType);
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.UNAUTHORIZED || e.getStatusCode() == HttpStatus.FORBIDDEN) {
                    throw new AnalysisFailedException("Inference service rejected the internal key", e);
                }
                throw new MediaNotAnalysableException(imageErrorDetail(e));
            } catch (ResourceAccessException | HttpServerErrorException e) {
                last = e;
            } catch (RestClientException e) {
                throw new AnalysisFailedException("Inference service returned an invalid response", e);
            }
        }
        throw new AnalysisFailedException("Inference service unavailable", last);
    }

    private String imageErrorDetail(HttpClientErrorException error) {
        try {
            var detail = json.readTree(error.getResponseBodyAsString()).path("detail");
            if (detail.isTextual() && !detail.asText().isBlank())
                return detail.asText();
        } catch (JsonProcessingException ignored) {
            // The response body may come from a proxy.
        }
        return "Could not analyse the image";
    }
}
