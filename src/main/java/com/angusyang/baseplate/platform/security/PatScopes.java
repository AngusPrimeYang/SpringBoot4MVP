package com.angusyang.baseplate.platform.security;

import java.util.Set;

/**
 * Personal Access Token scopes. A PAT authentication carries one
 * {@code SCOPE_<scope>} authority per granted scope and no ROLE_ authority,
 * so role-guarded endpoints (approve/reject, token management) stay closed
 * to PATs even when the token owner is an admin.
 */
public final class PatScopes {
    public static final String APPLICATIONS_READ = "applications:read";
    public static final String APPLICATIONS_WRITE = "applications:write";
    public static final String AUTHORITY_PREFIX = "SCOPE_";
    public static final Set<String> ALL = Set.of(APPLICATIONS_READ, APPLICATIONS_WRITE);

    private PatScopes() {}

    public static String authority(String scope) {
        return AUTHORITY_PREFIX + scope;
    }
}
