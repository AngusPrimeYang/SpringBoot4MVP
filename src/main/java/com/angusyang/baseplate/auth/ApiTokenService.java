package com.angusyang.baseplate.auth;

import com.angusyang.baseplate.platform.audit.Auditable;
import com.angusyang.baseplate.platform.error.ApiException;
import com.angusyang.baseplate.platform.error.ErrorCode;
import com.angusyang.baseplate.platform.security.PatScopes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Issues and revokes Personal Access Tokens. The plaintext token exists
 * only in the create response; the database keeps its SHA-256 hash.
 * Audited methods never receive the plaintext as an argument, so it cannot
 * leak into the audit trail.
 */
@Service
@Transactional
public class ApiTokenService {
    public static final String TOKEN_PREFIX = "bp_pat_";

    private final ApiTokenRepository repository;
    private final SecureRandom secureRandom = new SecureRandom();

    public ApiTokenService(ApiTokenRepository repository) {
        this.repository = repository;
    }

    public record CreatedToken(ApiToken token, String plaintext) {}

    @Auditable(action = "CREATE_API_TOKEN", resource = "api_token")
    public CreatedToken create(String owner, String name, List<String> scopes,
                               Integer expiresInDays) {
        List<String> validated = validateScopes(scopes);
        byte[] raw = new byte[32];
        secureRandom.nextBytes(raw);
        String plaintext = TOKEN_PREFIX
                + Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant expiresAt = expiresInDays == null ? null
                : Instant.now().plus(expiresInDays, ChronoUnit.DAYS);
        ApiToken token = new ApiToken(owner, name, sha256Hex(plaintext),
                displayPrefix(plaintext), validated, expiresAt);
        return new CreatedToken(repository.save(token), plaintext);
    }

    @Transactional(readOnly = true)
    public List<ApiToken> listOwn(String owner) {
        return repository.findByOwnerOrderByCreatedAtDesc(owner);
    }

    @Auditable(action = "REVOKE_API_TOKEN", resource = "api_token")
    public void revoke(String owner, Long id) {
        ApiToken token = repository.findByIdAndOwner(id, owner).orElseThrow(() ->
                new ApiException(ErrorCode.NOT_FOUND, "Token not found: " + id));
        if (!token.isRevoked()) {
            token.setRevokedAt(Instant.now());
        }
    }

    private List<String> validateScopes(List<String> scopes) {
        List<String> deduped = List.copyOf(new LinkedHashSet<>(scopes));
        for (String scope : deduped) {
            if (!PatScopes.ALL.contains(scope)) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED,
                        "Unknown scope: " + scope);
            }
        }
        return deduped;
    }

    /** Display hint like "bp_pat_ab12…" — enough to identify, useless to authenticate. */
    static String displayPrefix(String plaintext) {
        return plaintext.substring(0, TOKEN_PREFIX.length() + 4) + "…";
    }

    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
