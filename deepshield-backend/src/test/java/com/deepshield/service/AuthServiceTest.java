package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.deepshield.dto.ApiDtos.LoginRequest;
import com.deepshield.entity.User;
import com.deepshield.mapper.UserMapper;
import com.deepshield.repository.RefreshTokenRepository;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import com.deepshield.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private UserMapper userMapper;
    @Mock private AuditService auditService;
    @InjectMocks private AuthService authService;

    @Test
    void loginRejectsInvalidPassword() {
        User user = new User();
        user.setPassword("encoded");
        when(userRepository.findByEmailIgnoreCaseForUpdate("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("incorrect", "encoded")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> authService.login(new LoginRequest("user@example.com", "incorrect"), "127.0.0.1", "JUnit"));
    }
}
