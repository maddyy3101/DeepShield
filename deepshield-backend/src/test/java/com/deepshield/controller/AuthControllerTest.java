package com.deepshield.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepshield.dto.ApiDtos.AuthResponse;
import com.deepshield.dto.ApiDtos.TokenResponse;
import com.deepshield.dto.ApiDtos.UserResponse;
import com.deepshield.service.AuthService;
import com.deepshield.security.JwtFilter;
import com.deepshield.security.RateLimitFilter;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {
    @Autowired private MockMvc mockMvc;
    @MockBean private AuthService authService;
    @MockBean private JwtFilter jwtFilter;
    @MockBean private RateLimitFilter rateLimitFilter;

    @Test
    void loginReturnsToken() throws Exception {
        var token = new TokenResponse("access", "refresh", "Bearer", Instant.now());
        var user = new UserResponse(java.util.UUID.randomUUID(), "Test User", "user@example.com",
                null, null, "ANALYST", "ACTIVE", Instant.now());
        when(authService.login(any(), any(), any())).thenReturn(new AuthResponse(token, user));

        mockMvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token.accessToken").value("access"))
                .andExpect(jsonPath("$.user.email").value("user@example.com"));
        verify(rateLimitFilter).checkLogin("127.0.0.1", "user@example.com");
    }

    @Test
    void loginRejectsInvalidBody() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }
}
