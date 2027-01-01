# ADR 0004: Personal Access Tokens for systems and agents

## Decision

Two credential types, split by who is calling:

- **Humans use JWT.** Login issues a short-lived (60 min) HS256 JWT
  carrying the user's role (ADR 0003). Interactive, role-powered,
  expires quickly.
- **Systems and AI agents use Personal Access Tokens (PATs).** A logged-in
  user mints a PAT via `POST /api/auth/tokens`, choosing scopes
  (`applications:read`, `applications:write`) and an optional expiry in
  days. The token is `bp_pat_` + 32 random bytes (base64url); the
  plaintext is returned exactly once, and only its SHA-256 hash is stored
  (`api_tokens` table, unique index on the hash, plus a display prefix
  like `bp_pat_ab12…`).

A `PersonalAccessTokenFilter` runs before the JWT bearer filter: it
hashes the presented PAT, looks it up, and rejects unknown, revoked, or
expired tokens with the same 401 ProblemDetail contract as everything
else. A valid PAT authenticates as its owner with one `SCOPE_<scope>`
authority per granted scope — and **no `ROLE_` authority, even if the
owner is an admin**. Consequences, all deliberate:

- A PAT can never approve/reject (role-guarded) and can never manage
  tokens (management endpoints require a JWT role): a leaked PAT cannot
  mint more PATs.
- PAT access is **default-deny**. `SecurityConfig` holds one declarative
  table of the only endpoints a PAT may reach (method + path pattern +
  required scope: reads need `applications:read`, writes need
  `applications:write`, and write scope does not imply read), enforced by
  an `AuthorizationManager` on `/api/**`. Any endpoint not in the table —
  including future ones whose author forgets to declare PAT access — is
  closed to PATs with 403. This replaced per-method `requireScope` calls
  in the service layer, where a forgotten call would have left a PAT
  unrestricted. JWT authentications are not scope-limited and their
  behavior is unchanged; ownership rules still live in the service layer.
- Ownership rules apply unchanged: an admin's PAT sees only the admin's
  own application requests, not everyone's.
- Revocation is immediate (`revoked_at` timestamp) and independent of the
  owner's password or JWTs. `last_used_at` is stamped on each use so
  stale tokens are visible in listings.

Token creation and revocation are `@Auditable`; the plaintext never
passes through audited method arguments, logs, or the database.

## Why

The MCP entrance (Phase 2) needs a credential an agent process can hold
in an environment variable. A human's login JWT is the wrong tool: it
expires in an hour, carries the user's full role, and cannot be revoked
without rotating the signing secret for everyone. A read-only,
long-lived, individually revocable PAT is the least-privilege credential
for an agent — if it leaks, the blast radius is one user's read access,
and killing it is one DELETE. This mirrors how GitHub/OpenAI-style API
keys are used for automation while humans keep interactive sessions.

## Alternatives rejected

- **Longer JWT TTL for agents**: still full-role, still unrevocable.
- **OAuth2 client-credentials with an authorization server**: the right
  answer at multi-service scale, but heavy for a single-service
  baseplate; PATs give the same scope/revocation semantics with one
  table and one filter. The scope naming (`applications:read`) is
  OAuth2-style so a later migration keeps its vocabulary.
- **Storing the plaintext (or reversibly encrypted) token**: a database
  leak would hand out working credentials. Hash-only storage means the
  server itself cannot recover a token — shown once, then gone.
- **BCrypt for token hashing**: passwords are low-entropy and need a slow
  hash; a 32-byte random token is not brute-forceable, and lookup must be
  by indexed hash equality, which salted slow hashes cannot do. SHA-256
  is the standard choice here.
