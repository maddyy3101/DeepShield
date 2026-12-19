package com.deepshield.controller;

import com.deepshield.dto.ApiDtos.AuthResponse;
import com.deepshield.dto.ApiDtos.LoginRequest;
import com.deepshield.dto.ApiDtos.RegisterRequest;
import com.deepshield.dto.ApiDtos.TokenResponse;
import com.deepshield.entity.PasswordResetToken;
import com.deepshield.entity.RefreshToken;
import com.deepshield.entity.User;
import com.deepshield.repository.PasswordResetTokenRepository;
import com.deepshield.repository.RefreshTokenRepository;
import com.deepshield.repository.UserRepository;
import com.deepshield.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:sessions;MODE=PostgreSQL")
@AutoConfigureMockMvc
class SessionControllerTest {
    private static final String PASSWORD = "password123";
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private AuthService auth;
    @Autowired private UserRepository users;
    @Autowired private RefreshTokenRepository tokens;
    @Autowired private PasswordResetTokenRepository resets;

    @Test
    void refreshRotatesEachTimeAndReuseRevokesTheReplacement() throws Exception {
        var original = register().token();
        var first = refresh(original.refreshToken());
        var second = refresh(first.refreshToken());
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        rejected(original.refreshToken());
        rejected(second.refreshToken());
    }

    @Test
    void passwordChangeRevokesEverySession() throws Exception {
        var account = register();
        var other = login(account);
        mvc.perform(put("/api/users/change-password")
                .header("Authorization", "Bearer " + account.token().accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("currentPassword", PASSWORD, "newPassword", "updated123"))))
                .andExpect(status().isOk());
        assertThat(tokens.findByToken(account.token().refreshToken()).orElseThrow().isRevoked()).isTrue();
        assertThat(tokens.findByToken(other.refreshToken()).orElseThrow().isRevoked()).isTrue();
        rejected(account.token().refreshToken());
        rejected(other.refreshToken());
    }

    @Test
    void passwordResetRevokesEverySession() throws Exception {
        var account = register();
        var other = login(account);
        var reset = resetToken(user(account), Instant.now().plusSeconds(60), false);
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("token", reset.getToken(), "newPassword", "updated123"))))
                .andExpect(status().isOk());
        assertThat(tokens.findByToken(account.token().refreshToken()).orElseThrow().isRevoked()).isTrue();
        assertThat(tokens.findByToken(other.refreshToken()).orElseThrow().isRevoked()).isTrue();
        rejected(account.token().refreshToken());
        rejected(other.refreshToken());
    }

    @Test
    void logoutRevokesOnlyThePresentedTokenAndReturnsOkForUnknownTokens() throws Exception {
        var account = register();
        var other = login(account);
        String target = account.token().refreshToken();
        for (String token : new String[] {target, target, "unknown"}) {
            mvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON).content(refreshBody(token)))
                    .andExpect(status().isOk());
        }
        assertThat(tokens.findByToken(other.refreshToken()).orElseThrow().isRevoked()).isFalse();
        rejected(target);
    }

    @Test
    void inactiveUserCannotRefresh() throws Exception {
        var account = register();
        User user = user(account);
        user.setStatus(User.Status.LOCKED);
        users.save(user);
        rejected(account.token().refreshToken());
    }

    @Test
    void cleanupRemovesExpiredRefreshAndExpiredOrUsedResetTokens() {
        var account = register();
        var user = user(account);
        var expired = new RefreshToken();
        expired.setToken(UUID.randomUUID().toString());
        expired.setUser(user);
        expired.setExpiresAt(Instant.now().minusSeconds(60));
        var expiredId = tokens.save(expired).getId();
        var expiredReset = resetToken(user, Instant.now().minusSeconds(60), false);
        var usedReset = resetToken(user, Instant.now().plusSeconds(60), true);
        var validReset = resetToken(user, Instant.now().plusSeconds(60), false);

        auth.cleanUpTokens();

        assertThat(tokens.findById(expiredId)).isEmpty();
        assertThat(tokens.findByToken(account.token().refreshToken())).isPresent();
        assertThat(resets.findById(expiredReset.getId())).isEmpty();
        assertThat(resets.findById(usedReset.getId())).isEmpty();
        assertThat(resets.findById(validReset.getId())).isPresent();
    }

    private AuthResponse register() {
        return auth.register(new RegisterRequest("Test User", UUID.randomUUID() + "@example.com", PASSWORD,
                null, null, null));
    }

    private User user(AuthResponse account) {
        return users.findById(account.user().id()).orElseThrow();
    }

    private TokenResponse login(AuthResponse account) {
        return auth.login(new LoginRequest(account.user().email(), PASSWORD), "127.0.0.1", "JUnit").token();
    }

    private PasswordResetToken resetToken(User user, Instant expiry, boolean used) {
        var token = new PasswordResetToken();
        token.setToken(UUID.randomUUID().toString());
        token.setUser(user);
        token.setExpiresAt(expiry);
        token.setUsed(used);
        return resets.save(token);
    }

    private TokenResponse refresh(String token) throws Exception {
        var response = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(token)))
                .andExpect(status().isOk()).andReturn().getResponse();
        return json.readValue(response.getContentAsString(), TokenResponse.class);
    }

    private void rejected(String token) throws Exception {
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refreshBody(token)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid refresh token"));
    }

    private String refreshBody(String token) throws Exception {
        return json.writeValueAsString(Map.of("refreshToken", token));
    }
}
