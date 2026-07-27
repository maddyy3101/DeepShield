package com.deepshield.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Enforces a lightweight in-memory request limit for sensitive endpoints. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MILLIS = 60_000L;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int requestsPerMinute;
    private final ObjectMapper objectMapper;

    /** Creates the filter with the configured per-IP request limit. */
    public RateLimitFilter(@Value("${app.rate-limit.requests-per-minute}") int requestsPerMinute,
            ObjectMapper objectMapper) {
        this.requestsPerMinute = requestsPerMinute;
        this.objectMapper = objectMapper;
    }

    /** Applies the rate limit before protected endpoint processing. */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!isLimitedPath(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }
        String key = request.getRemoteAddr() + ':' + request.getRequestURI();
        if (!tryAcquire(key)) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), Map.of(
                    "timestamp", Instant.now().toString(),
                    "message", "Rate limit exceeded. Please try again later."));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isLimitedPath(String path) {
        return "/api/auth/login".equals(path) || "/api/videos/upload".equals(path);
    }

    private boolean tryAcquire(String key) {
        long now = System.currentTimeMillis();
        Window window = windows.compute(key, (ignored, existing) -> {
            if (existing == null || now - existing.startedAt > WINDOW_MILLIS) {
                return new Window(now, 1);
            }
            return new Window(existing.startedAt, existing.requests + 1);
        });
        return window.requests <= requestsPerMinute;
    }

    private record Window(long startedAt, int requests) {
    }
}
