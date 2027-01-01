# ADR 0003: Stateless JWT + MCP-ready service layer

## Decision

Authentication is stateless JWT (HS256, self-issued at login, validated by
Spring Security's OAuth2 resource-server support). Business rules live in
service classes with plain Java signatures; controllers are thin adapters.
Auditing is an AOP concern (`@Auditable`) recording a `source` field,
currently always `REST`.

## Why

Phase 2 exposes the same services as MCP tools. If rules lived in
controllers, the MCP entrance would either duplicate them or call REST
internally — both wrong. With rules in the service layer, an MCP tool is
just another adapter, and the audit trail can mark agent-initiated actions
with `source=MCP` while reusing identical permission checks.

Stateless JWT keeps the baseplate horizontally scalable and matches how
enterprise APIs are consumed by systems and agents alike. HS256 with an
environment-provided secret is sufficient for a single-service baseplate;
RS256/JWKS becomes relevant when multiple services must verify tokens.

## Alternatives rejected

- Session cookies: poor fit for API/agent consumers.
- jjwt: its Jackson integration targets Jackson 2; Boot 4 ships Jackson 3.
  Nimbus JOSE (already transitive via the resource-server starter) signs
  and verifies without extra dependencies.
