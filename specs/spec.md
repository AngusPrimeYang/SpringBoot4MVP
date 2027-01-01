# Spec: Enterprise API Baseplate — Phase 1

## Purpose

Prove, with running code and tests, an enterprise API baseplate on
Spring Boot 4 whose service layer can later be exposed to AI agents via
MCP without duplicating authorization, validation, or auditing.

## Scope (Phase 1)

- Stateless JWT authentication (login endpoint, BCrypt, role claims).
- Role-based authorization: USER owns application requests; ADMIN approves.
- Sample business: application requests, guarded state machine
  DRAFT → SUBMITTED → APPROVED / REJECTED.
- Cross-cutting platform: ProblemDetail errors with stable error codes and
  traceId; @Auditable AOP audit log; traceId filter with masked request
  logging; JPA auditing + optimistic locking; sort-field whitelist.
- OpenAPI documentation with JWT bearer scheme; Actuator health/info only.
- H2 for dev/test; PostgreSQL via Docker Compose is Phase 3.

Out of scope: frontend, microservices, Kubernetes, MCP server (Phase 2),
user registration, refresh tokens.

## Personal Access Tokens (added after Phase 2)

Humans authenticate with JWT; systems and AI agents use Personal Access
Tokens (see docs/decisions/0004).

- `POST /api/auth/tokens` (JWT only) mints a PAT: `{name, scopes[],
  expiresInDays?}` → 201 with the plaintext token shown exactly once.
  Scopes are `applications:read` and/or `applications:write`; unknown
  scopes return 400. Only the SHA-256 hash is stored.
- `GET /api/auth/tokens` (JWT only) lists the caller's tokens with
  prefix, scopes, status (ACTIVE/REVOKED/EXPIRED), timestamps — never
  plaintext, never hash.
- `DELETE /api/auth/tokens/{id}` (JWT only) revokes the caller's own
  token; another user's token returns 404.
- A PAT presented as `Authorization: Bearer bp_pat_...` authenticates as
  its owner with `SCOPE_<scope>` authorities and no role: it cannot
  approve/reject, cannot manage tokens (403), and sees only the owner's
  data even if the owner is an admin. Unknown/revoked/expired PATs
  return 401 ProblemDetail. Read operations require
  `applications:read`, write operations `applications:write` (write does
  not imply read); missing scope returns 403. JWT behavior is unchanged.
- Token creation/revocation are audited; plaintext never enters audit
  rows or logs.

## Acceptance criteria

1. Unauthenticated API access returns 401 ProblemDetail with errorCode
   and traceId.
2. Login with seeded demo accounts returns a JWT granting API access;
   wrong credentials return a generic 401.
3. Validation failures return 400 ProblemDetail listing field errors.
4. Legal transitions succeed; illegal transitions return 409.
5. USER attempting ADMIN action returns 403.
6. Audited actions write audit rows (actor, action, source=REST, result).
7. Non-whitelisted sort fields return 400.
8. `./mvnw test` passes; app boots and serves health + login + create.
9. PAT: read-scope token lists applications but cannot create (403);
   write-scope token creates; revoked/expired/unknown tokens return 401;
   a PAT calling token management returns 403; token listings expose
   neither plaintext nor hash; an admin's PAT cannot approve and sees
   only the admin's own data.

## Design constraints

- Single-module app, packages `platform` / `auth` / `sample`
  (see docs/decisions/0001).
- Service layer is entrance-agnostic: no servlet types in service APIs,
  so MCP tools can call the same methods in Phase 2.
- No secrets in repo; JWT secret via environment variable with a
  dev-only default clearly marked.
