# ADR 0002: RFC 9457 ProblemDetail as the single error contract

## Decision

Every error response — validation, business rules, 401, 403, unexpected
500 — is an RFC 9457 `ProblemDetail` with two extra properties:
`errorCode` (stable, machine-readable) and `traceId` (correlates with
logs and the `X-Trace-Id` response header).

## Why

Clients (and later, AI agents via MCP) need one parseable shape and
stable codes to branch on; human-readable `detail` may change, codes may
not. Stack traces and internal messages never leak: the 500 handler logs
the exception server-side and returns a generic detail.

## Alternatives rejected

- Custom error DTO: reinvents a standard, worse tooling support.
- Spring's default error body: shape differs by error source, no stable
  business error code.
