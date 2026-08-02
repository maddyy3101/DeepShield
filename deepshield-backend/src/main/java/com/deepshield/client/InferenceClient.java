package com.deepshield.client;

import com.deepshield.client.InferenceDtos.Response;
import com.deepshield.exception.Exceptions.AnalysisFailedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.util.*;
import java.nio.file.*;

@Component
public class InferenceClient {
    private final RestClient client;
    private final int retries;

    public InferenceClient(@Value("${app.inference.base-url}") String url, @Value("${app.inference.retries}") int r) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(300_000);
        client = RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
        retries = r;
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
}
