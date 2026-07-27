package com.deepshield.repository;

import com.deepshield.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
    Optional<PasswordResetToken> findByTokenAndUsedFalse(String token);
}
