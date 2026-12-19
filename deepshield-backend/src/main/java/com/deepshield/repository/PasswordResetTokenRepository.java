package com.deepshield.repository;

import com.deepshield.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.*;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
    Optional<PasswordResetToken> findByTokenAndUsedFalse(String token);

    @Query("select t.user.id from PasswordResetToken t where t.token = :token")
    Optional<UUID> findUserIdByToken(String token);

    @Modifying
    @Query("delete from PasswordResetToken t where t.used = true or t.expiresAt <= :now")
    void deleteExpiredOrUsed(Instant now);
}
