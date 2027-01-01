package com.angusyang.baseplate.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Personal Access Token record. Only the SHA-256 hash of the token is
 * stored; the plaintext is shown once at creation and never persisted,
 * logged, or returned again. {@code prefix} is a display hint so users can
 * tell tokens apart in listings.
 */
@Entity
@Table(name = "api_tokens")
public class ApiToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String owner;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false, length = 32)
    private String prefix;

    /** Comma-separated scope names, e.g. "applications:read,applications:write". */
    @Column(nullable = false, length = 255)
    private String scopes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected ApiToken() {}

    public ApiToken(String owner, String name, String tokenHash, String prefix,
                    List<String> scopes, Instant expiresAt) {
        this.owner = owner;
        this.name = name;
        this.tokenHash = tokenHash;
        this.prefix = prefix;
        this.scopes = String.join(",", scopes);
        this.createdAt = Instant.now();
        this.expiresAt = expiresAt;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public boolean isUsable(Instant now) {
        return !isRevoked() && !isExpired(now);
    }

    public String status(Instant now) {
        if (isRevoked()) return "REVOKED";
        if (isExpired(now)) return "EXPIRED";
        return "ACTIVE";
    }

    public List<String> scopeList() {
        return Arrays.stream(scopes.split(",")).filter(s -> !s.isBlank()).toList();
    }

    public Long getId() { return id; }
    public String getOwner() { return owner; }
    public String getName() { return name; }
    public String getTokenHash() { return tokenHash; }
    public String getPrefix() { return prefix; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public Instant getLastUsedAt() { return lastUsedAt; }

    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
