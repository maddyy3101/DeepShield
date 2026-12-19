package com.deepshield.security;

import com.deepshield.exception.Exceptions.RateLimitExceededException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Enforces a lightweight in-memory request limit for sensitive endpoints. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MILLIS = 60_000L;
    private static final String LOGIN = "/api/auth/login";

    private final Map<Key, Window> windows = new ConcurrentHashMap<>();
    private final int requestsPerMinute;
    private final int sensitiveRequestsPerMinute;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Autowired
    public RateLimitFilter(@Value("${app.rate-limit.requests-per-minute}") int requestsPerMinute,
            @Value("${app.rate-limit.sensitive-requests-per-minute:5}") int sensitiveRequestsPerMinute,
            ObjectMapper objectMapper) {
        this(requestsPerMinute, sensitiveRequestsPerMinute, objectMapper, Clock.systemUTC());
    }

    RateLimitFilter(int requestsPerMinute, int sensitiveRequestsPerMinute, ObjectMapper objectMapper, Clock clock) {
        this.requestsPerMinute = requestsPerMinute;
        this.sensitiveRequestsPerMinute = sensitiveRequestsPerMinute;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /** Applies the rate limit before protected endpoint processing. */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        int limit = limitForPath(path);
        if (!"POST".equals(request.getMethod()) || limit == 0) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!tryAcquire(new Key(request.getRemoteAddr(), path, null), limit)) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), Map.of(
                    "timestamp", clock.instant().toString(),
                    "message", RateLimitExceededException.MESSAGE));
            return;
        }
        filterChain.doFilter(request, response);
    }

    /** Applies the account-specific limit after Spring has deserialized the login body. */
    public void checkLogin(String ip, String email) {
        if (!tryAcquire(new Key(ip, LOGIN, email.toLowerCase(Locale.ROOT)), sensitiveRequestsPerMinute)) {
            throw new RateLimitExceededException();
        }
    }

    @Scheduled(fixedDelay = WINDOW_MILLIS)
    void cleanUpWindows() {
        long now = clock.millis();
        windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt >= WINDOW_MILLIS);
    }

    private int limitForPath(String path) {
        return switch (path) {
            case "/api/auth/register", "/api/auth/forgot-password", "/api/auth/reset-password" -> sensitiveRequestsPerMinute;
            case LOGIN, "/api/auth/refresh", "/api/auth/logout", "/api/videos/upload" -> requestsPerMinute;
            default -> 0;
        };
    }

    private boolean tryAcquire(Key key, int limit) {
        long now = clock.millis();
        Window window = windows.compute(key, (ignored, existing) -> {
            if (existing == null || now - existing.startedAt >= WINDOW_MILLIS) {
                return new Window(now, 1);
            }
            return existing.requests > limit ? existing : new Window(existing.startedAt, existing.requests + 1);
        });
        return window.requests <= limit;
    }

    private record Key(String ip, String path, String email) {
    }

    private record Window(long startedAt, long requests) {
    }
}
