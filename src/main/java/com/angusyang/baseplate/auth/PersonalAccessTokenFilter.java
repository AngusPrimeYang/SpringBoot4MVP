package com.angusyang.baseplate.auth;

import com.angusyang.baseplate.platform.error.ErrorCode;
import com.angusyang.baseplate.platform.error.ProblemDetailWriter;
import com.angusyang.baseplate.platform.security.PatScopes;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Authenticates {@code Authorization: Bearer bp_pat_...} requests by hash
 * lookup. Runs inside the security filter chain, before the JWT
 * BearerTokenAuthenticationFilter (which is configured to ignore PATs).
 * A PAT authentication carries the owner as principal and one
 * {@code SCOPE_<scope>} authority per granted scope — never a ROLE_, so
 * admin-only and token-management endpoints stay closed to PATs.
 * Unknown, revoked, or expired PATs fail here with 401 ProblemDetail;
 * they never fall through to JWT validation.
 */
@Component
public class PersonalAccessTokenFilter extends OncePerRequestFilter {
    private final ApiTokenRepository repository;

    public PersonalAccessTokenFilter(ApiTokenRepository repository) {
        this.repository = repository;
    }

    /** Extracts the PAT plaintext from the Authorization header, or null if not a PAT. */
    public static String extractPat(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || header.length() < 7
                || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = header.substring(7).trim();
        return token.startsWith(ApiTokenService.TOKEN_PREFIX) ? token : null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String plaintext = extractPat(request);
        if (plaintext == null) {
            chain.doFilter(request, response);
            return;
        }
        Instant now = Instant.now();
        Optional<ApiToken> found = repository.findByTokenHash(
                ApiTokenService.sha256Hex(plaintext));
        if (found.isEmpty() || !found.get().isUsable(now)) {
            ProblemDetailWriter.write(response, ErrorCode.UNAUTHENTICATED);
            return;
        }
        ApiToken token = found.get();
        List<SimpleGrantedAuthority> authorities = token.scopeList().stream()
                .map(scope -> new SimpleGrantedAuthority(PatScopes.authority(scope)))
                .toList();
        var authentication = new UsernamePasswordAuthenticationToken(
                token.getOwner(), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        repository.touchLastUsedAt(token.getId(), now);
        chain.doFilter(request, response);
    }
}
