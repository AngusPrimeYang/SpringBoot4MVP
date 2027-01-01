# ADR 0001: Single module with package boundaries (for now)

## Decision

Phase 1 is one Maven module with packages `platform`, `auth`, `sample`,
instead of separate `baseplate-starter` / `sample-app` / `mcp-server`
modules.

## Why

The portfolio goal is a running, testable baseplate fast. Multi-module
auto-configuration adds build and wiring overhead before any behavior is
proven. Package boundaries keep the platform extractable: nothing in
`sample` is imported by `platform`, and the service layer exposes plain
Java methods.

## Revisit when

Phase 2 adds the MCP entrance. If the MCP tools need a separate deployable,
split `mcp-server` out then; extract `baseplate-starter` only when a second
consumer exists.
