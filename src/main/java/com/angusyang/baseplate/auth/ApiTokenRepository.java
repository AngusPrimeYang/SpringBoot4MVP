package com.angusyang.baseplate.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ApiTokenRepository extends JpaRepository<ApiToken, Long> {
    Optional<ApiToken> findByTokenHash(String tokenHash);

    List<ApiToken> findByOwnerOrderByCreatedAtDesc(String owner);

    Optional<ApiToken> findByIdAndOwner(Long id, String owner);

    /**
     * Best-effort usage stamp in its own transaction, so it never joins or
     * rolls back the business transaction of the request being served.
     */
    @Modifying
    @Transactional
    @Query("update ApiToken t set t.lastUsedAt = :now where t.id = :id")
    int touchLastUsedAt(@Param("id") Long id, @Param("now") Instant now);
}
