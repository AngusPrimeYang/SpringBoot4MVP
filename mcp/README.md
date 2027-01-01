# Baseplate MCP Server

Node.js stdio MCP server exposing the Enterprise API Baseplate to AI
agents. Produced by running the author's `speckit-api-to-mcp` skill
([AngusPrimeYang/skills](https://github.com/AngusPrimeYang/skills/tree/main/speckit-api-to-mcp))
stages 0–8 against this repo: Speckit constitution/rules → call guides
(`guides/`, one md per function) → this server → `dist/` → verification
against the running baseplate.

Tools:

| Tool | Guide | Scope | Notes |
|------|-------|-------|-------|
| `list_applications` | guides/list-applications.md | `applications:read` | pagination + sort whitelist |
| `get_application` | guides/get-application.md | `applications:read` | owner/ADMIN only |
| `create_application` | guides/create-application.md | `applications:write` | creates a DRAFT |
| `update_application` | guides/update-application.md | `applications:write` | own DRAFT only |
| `submit_application` | guides/submit-application.md | `applications:write` | DRAFT -> SUBMITTED |

Delete, approve and reject are **deliberately not exposed** as tools (and
have no call guides): an agent may create, edit and submit drafts, but
destructive and approval actions stay with humans. For full use, mint a
PAT with both `applications:read` and `applications:write` scopes; a
read-only PAT can only call the two read tools.

There is **no login tool** (see guides/authentication.md): tool arguments
are filled by the model, so credentials must never pass through them.
Authentication is injected via environment variables in the MCP client
config, outside the model's view. API errors surface the ProblemDetail
`errorCode` and `traceId` unchanged.

## Run

Start the baseplate first (`./mvnw spring-boot:run` in repo root), then:

```bash
cd mcp
npm install
npm run build   # tsc -> dist/*.mjs + dist/package.json
node dist/index.mjs
```

Environment:

- `BASEPLATE_TOKEN` — preferred. A Personal Access Token you minted
  outside the model (`POST /api/auth/tokens` with a login JWT; choose the
  `applications:read` + `applications:write` scopes for full use, or read-only `applications:read` for query-only agents), used directly as
  the Bearer token. A PAT is long-lived, scope-limited, and individually
  revocable — the right credential for an agent. A login JWT also works
  here but expires in 60 minutes and carries your full role.
- `BASEPLATE_USERNAME` + `BASEPLATE_PASSWORD` — fallback. The server
  logs in itself on first use and re-logs-in automatically on 401.
- `BASEPLATE_BASE_URL` — default `http://localhost:8080`
- `BASEPLATE_MCP_PORT` — reserved for a future SSE transport, default `8895`

If neither credential form is set, tools return a clear configuration
error. Tokens/passwords are never logged or returned to the model.

## Client config example (opencode-style)

```json
{
  "mcpServers": {
    "baseplate": {
      "command": "node",
      "args": ["/absolute/path/to/SpringBoot4MVP/mcp/dist/index.mjs"],
      "env": {
        "BASEPLATE_BASE_URL": "http://localhost:8080",
        "BASEPLATE_TOKEN": "<pat-obtained-outside-the-model>"
      }
    }
  }
}
```

Or use the fallback credential pair instead of `BASEPLATE_TOKEN`:

```json
"env": {
  "BASEPLATE_BASE_URL": "http://localhost:8080",
  "BASEPLATE_USERNAME": "<username>",
  "BASEPLATE_PASSWORD": "<password>"
}
```

Then ask the agent to call the tools directly — no login step.
