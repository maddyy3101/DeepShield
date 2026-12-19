package com.deepshield.security;

import com.deepshield.exception.Exceptions.RateLimitExceededException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitFilterTest {
    private static final String FIRST_IP = "192.0.2.1";
    private static final String SECOND_IP = "192.0.2.2";
    private final Clock clock = mock(Clock.class);
    private final RateLimitFilter filter = new RateLimitFilter(4, 2, new ObjectMapper(), clock);

    @ParameterizedTest
    @CsvSource({"/api/auth/login,4", "/api/videos/upload,4", "/api/auth/register,2", "/api/auth/forgot-password,2",
            "/api/auth/reset-password,2", "/api/auth/refresh,4", "/api/auth/logout,4"})
    void appliesSeparateIpAndPathLimitsWithoutTrustingForwardingHeader(String path, int limit) throws Exception {
        when(clock.instant()).thenReturn(Instant.EPOCH);
        for (int request = 0; request < limit; request++) {
            assertThat(post(path, FIRST_IP, null)).isEqualTo(200);
        }
        assertThat(post(path, FIRST_IP, SECOND_IP)).isEqualTo(429);
        assertThat(post(path, SECOND_IP, FIRST_IP)).isEqualTo(200);
        String otherPath = path.equals("/api/auth/login") ? "/api/auth/register" : "/api/auth/login";
        assertThat(post(otherPath, FIRST_IP, null)).isEqualTo(200);
    }

    @Test
    void loginLimitUsesRemoteAddressAndCaseInsensitiveEmail() {
        filter.checkLogin(FIRST_IP, "Analyst@example.com");
        filter.checkLogin(FIRST_IP, "analyst@example.com");
        assertThrows(RateLimitExceededException.class, () -> filter.checkLogin(FIRST_IP, "ANALYST@example.com"));
        filter.checkLogin(FIRST_IP, "other@example.com");
        filter.checkLogin(SECOND_IP, "analyst@example.com");
    }

    @Test
    void cleanupRemovesExpiredWindowsAndKeepsCurrentOnes() throws Exception {
        assertThat(post("/api/auth/login", FIRST_IP, null)).isEqualTo(200);
        when(clock.millis()).thenReturn(30_000L);
        assertThat(post("/api/auth/register", FIRST_IP, null)).isEqualTo(200);
        when(clock.millis()).thenReturn(60_000L);

        filter.cleanUpWindows();

        assertThat((Map<?, ?>) ReflectionTestUtils.getField(filter, "windows")).hasSize(1);
        assertThat(post("/api/auth/login", FIRST_IP, null)).isEqualTo(200);
    }

    private int post(String path, String remote, String forwarded) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(remote);
        if (forwarded != null) request.addHeader("X-Forwarded-For", forwarded);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }
}
