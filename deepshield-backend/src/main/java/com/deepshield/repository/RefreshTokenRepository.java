package com.deepshield.repository;

import com.deepshield.entity.RefreshToken;
import com.deepshield.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.*;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByToken(String token);

    @Query("select t.user.id from RefreshToken t where t.token = :token")
    Optional<UUID> findUserIdByToken(String token);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.user = :user and t.revoked = false")
    void revokeAllByUser(User user);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt <= :now")
    void deleteExpired(Instant now);
}
