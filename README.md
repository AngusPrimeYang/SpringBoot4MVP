# Enterprise API Baseplate (Spring Boot 4)

A personal portfolio project: an enterprise API baseplate built with
**Spring Boot 4 / Java 21**, designed so one service layer serves two
entrances — **REST and MCP**.

> One enterprise API, two entrances. Humans and systems call REST;
> AI agents call MCP tools. Authorization, validation, state rules
> and auditing are written once, in the service layer, and shared by both.

## Why this exists

Enterprise Java used to mean hand-rolled interceptors, exception handling,
access protection and job templates. Those concerns are templated now.
What still differentiates a senior engineer is knowing what the baseplate
must contain — security defaults, audit trail, stable error contracts,
permission boundaries — and delivering it fast with an AI-native workflow:
spec first, model executes, tests and review keep it honest.

## Features

- **Spring Security + stateless JWT** — login issues HS256 JWTs, validated
  by the OAuth2 resource-server support; BCrypt password hashing;
  method-level `@PreAuthorize`; CORS whitelist from config; security headers.
- **Personal Access Tokens for systems/agents** — humans use JWT, agents
  use scoped, revocable PATs (`applications:read` / `applications:write`),
  hash-only storage, plaintext shown once, no role powers even for an
  admin's token, and default-deny: a PAT reaches only endpoints explicitly
  declared for its scope (see ADR 0004).
- **Unified errors** — RFC 9457 `ProblemDetail` everywhere, stable
  `errorCode`, `traceId` in every response, no stack-trace leakage.
- **AOP audit trail** — `@Auditable` annotation records actor, action,
  resource, result, duration and source (currently `REST`; the MCP
  entrance calls REST over HTTP, see below),
  in its own transaction so it survives business rollbacks.
- **Traceability** — `X-Trace-Id` filter + MDC, request logging with
  sensitive-parameter masking.
- **JPA conventions** — auditing fields (`createdBy/at`, `updatedBy/at`),
  optimistic locking via `@Version`, pagination with a sort-field whitelist.
- **Sample business module** — application requests with a guarded state
  machine (`DRAFT → SUBMITTED → APPROVED/REJECTED`), ownership rules,
  Bean Validation.
- **OpenAPI** — springdoc-generated docs, Swagger UI with JWT bearer auth.
- **Actuator** — only `health` and `info` exposed.

## Quickstart

Requires JDK 21. No system Maven needed (wrapper included).

```bash
./mvnw spring-boot:run
```

Demo accounts (seeded for local evaluation only):

| Username | Password   | Role  |
|----------|------------|-------|
| `admin`  | `admin123` | ADMIN |
| `user`   | `user123`  | USER  |

```bash
# Login
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"user","password":"user123"}' | jq -r .accessToken)

# Create + submit an application
curl -s -X POST localhost:8080/api/applications \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"title":"VPN access request","description":"For remote work"}'
```

Swagger UI: <http://localhost:8080/swagger-ui.html> ·
Health: <http://localhost:8080/actuator/health>

### Personal Access Tokens (for scripts and AI agents)

A login JWT expires in 60 minutes and carries your full role — the wrong
credential to hand an agent. Mint a scoped PAT instead (plaintext is
shown once; only its SHA-256 hash is stored):

```bash
# Mint a read-only PAT (JWT required; a PAT cannot manage tokens)
PAT=$(curl -s -X POST localhost:8080/api/auth/tokens \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"mcp-agent","scopes":["applications:read"],"expiresInDays":90}' \
  | jq -r .token)

# Use it like any Bearer token — read-only, owner-scoped, revocable
curl -s localhost:8080/api/applications -H "Authorization: Bearer $PAT"

# List / revoke your tokens (JWT required)
curl -s localhost:8080/api/auth/tokens -H "Authorization: Bearer $TOKEN"
curl -s -X DELETE localhost:8080/api/auth/tokens/<id> \
  -H "Authorization: Bearer $TOKEN"
```

This is the credential the MCP server expects in `BASEPLATE_TOKEN`
(see [mcp/README.md](mcp/README.md)).

Run tests:

```bash
./mvnw test
```

## API overview

| Method | Path                              | Role        | Notes                    |
|--------|-----------------------------------|-------------|--------------------------|
| POST   | `/api/auth/login`                 | public      | Returns JWT              |
| POST   | `/api/auth/tokens`                | USER, ADMIN | Mint PAT, plaintext once |
| GET    | `/api/auth/tokens`                | USER, ADMIN | Own PATs, no secrets     |
| DELETE | `/api/auth/tokens/{id}`           | owner       | Revoke PAT               |
| POST   | `/api/applications`               | USER, ADMIN | Create draft             |
| GET    | `/api/applications`               | USER, ADMIN | Own items; admin sees all |
| GET    | `/api/applications/{id}`          | owner/admin |                          |
| PUT    | `/api/applications/{id}`          | owner       | DRAFT only               |
| DELETE | `/api/applications/{id}`          | owner       | DRAFT only               |
| POST   | `/api/applications/{id}/submit`   | owner       | DRAFT → SUBMITTED        |
| POST   | `/api/applications/{id}/approve`  | ADMIN       | SUBMITTED → APPROVED     |
| POST   | `/api/applications/{id}/reject`   | ADMIN       | SUBMITTED → REJECTED     |

## Project layout

```
src/main/java/com/angusyang/baseplate/
  platform/   error handling, audit AOP, security, JPA base, web filters
  auth/       users, login, Personal Access Tokens, demo seeding
  sample/     application-request business module (controller + service)
specs/        spec-driven development artifacts (source of truth)
docs/decisions/  architecture decision records
.specify/     Speckit constitution (derived from specs + ADRs)
mcp/          Node.js stdio MCP server + call guides (see mcp/README.md)
```

## Built with an AI workflow

This project is deliberately built the way I work: architecture judgment
and boundaries defined by a senior engineer, implementation executed with
AI models against a written spec ([specs/spec.md](specs/spec.md)), quality
locked in by tests and decision records
([docs/decisions/](docs/decisions/)).

Phase 2 added the MCP entrance by running my own `speckit-api-to-mcp`
skill from [AngusPrimeYang/skills](https://github.com/AngusPrimeYang/skills)
end to end (stages 0-8): Speckit constitution and rules derived from the
existing spec/ADRs, one call guide per function (`mcp/guides/`), then a
Node.js stdio MCP server (`mcp/`, compiled to `mcp/dist/`) verified
against the running baseplate. The MCP server is an external process that
calls the REST API over HTTP, so the same service-layer permissions,
validation and auditing apply unchanged; audit rows therefore record
source `REST`. It deliberately has no `login` tool: tool arguments are
filled by the model, so credentials are injected via environment variables
in the MCP client config (`BASEPLATE_TOKEN`, or username/password the
server uses to log in itself) and never pass through the model. Tools: `list_applications` / `get_application`
(`applications:read` scope) and `create_application` /
`update_application` / `submit_application` (`applications:write`
scope). Delete, approve and reject are deliberately not exposed: an
agent may create, edit and submit drafts, but destructive and approval
actions stay with humans.

## Status

Phase 1 (baseplate + sample + tests) and Phase 2 (MCP entrance via
speckit-api-to-mcp) done; Personal Access Tokens added after Phase 2 so
agents hold a scoped, revocable credential instead of a human's JWT.
Personal project — not production experience.
