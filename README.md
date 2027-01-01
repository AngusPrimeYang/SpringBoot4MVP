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

Run tests:

```bash
./mvnw test
```

## API overview

| Method | Path                              | Role        | Notes                    |
|--------|-----------------------------------|-------------|--------------------------|
| POST   | `/api/auth/login`                 | public      | Returns JWT              |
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
  auth/       users, login, demo seeding
  sample/     application-request business module (controller + service)
specs/        spec-driven development artifacts (source of truth)
docs/decisions/  architecture decision records
.specify/     Speckit constitution (derived from specs + ADRs)
mcp/          Node.js stdio MCP server + call guides (see mcp/README.md)
```

## Deploy to Kubernetes (kind + Helm)

The baseplate is containerized (`deploy/Dockerfile`, multi-stage,
non-root) and deployed to a local kind cluster with a Helm chart:
2 replicas, Actuator startup/liveness/readiness probes, HPA, PDB,
Traefik Ingress, and a PostgreSQL StatefulSet so replicas share one
database. CI creates the cluster and smoke-tests through Ingress.
See [deploy/README.md](deploy/README.md) for the runbook, the
ECS→Kubernetes mapping, failure drills, and the honest boundaries
(personal deployment practice, not production cluster operations).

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
server uses to log in itself) and never pass through the model. Read-only
tools (`list_applications`, `get_application`) came first; write tools are
a later batch.

## Status

Phase 1 (baseplate + sample + tests) and Phase 2 (MCP entrance via
speckit-api-to-mcp) done.
Personal project — not production experience.
