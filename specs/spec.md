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

## Design constraints

- Single-module app, packages `platform` / `auth` / `sample`
  (see docs/decisions/0001).
- Service layer is entrance-agnostic: no servlet types in service APIs,
  so MCP tools can call the same methods in Phase 2.
- No secrets in repo; JWT secret via environment variable with a
  dev-only default clearly marked.
