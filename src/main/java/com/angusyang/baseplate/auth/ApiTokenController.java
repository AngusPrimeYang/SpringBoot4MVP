package com.angusyang.baseplate.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * PAT management. JWT-only by design: every method requires a ROLE_
 * authority, which PAT authentications never carry, so a PAT cannot mint,
 * list, or revoke tokens (403).
 */
@RestController
@RequestMapping("/api/auth/tokens")
public class ApiTokenController {
    private final ApiTokenService service;

    public ApiTokenController(ApiTokenService service) {
        this.service = service;
    }

    public record CreateTokenRequest(
            @NotBlank @Size(max = 100) String name,
            @NotEmpty List<@NotBlank String> scopes,
            @Min(1) @Max(3650) Integer expiresInDays) {}

    /** The only response that ever contains the plaintext token. */
    public record CreateTokenResponse(Long id, String name, String prefix,
                                      List<String> scopes, Instant expiresAt,
                                      String token) {}

    public record TokenSummary(Long id, String name, String prefix, List<String> scopes,
                               String status, Instant createdAt, Instant expiresAt,
                               Instant revokedAt, Instant lastUsedAt) {
        static TokenSummary from(ApiToken token) {
            return new TokenSummary(token.getId(), token.getName(), token.getPrefix(),
                    token.scopeList(), token.status(Instant.now()), token.getCreatedAt(),
                    token.getExpiresAt(), token.getRevokedAt(), token.getLastUsedAt());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public CreateTokenResponse create(Authentication authentication,
                                      @Valid @RequestBody CreateTokenRequest request) {
        ApiTokenService.CreatedToken created = service.create(authentication.getName(),
                request.name(), request.scopes(), request.expiresInDays());
        ApiToken token = created.token();
        return new CreateTokenResponse(token.getId(), token.getName(), token.getPrefix(),
                token.scopeList(), token.getExpiresAt(), created.plaintext());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public List<TokenSummary> list(Authentication authentication) {
        return service.listOwn(authentication.getName()).stream()
                .map(TokenSummary::from).toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public void revoke(Authentication authentication, @PathVariable Long id) {
        service.revoke(authentication.getName(), id);
    }
}
