# Baseplate MCP Server

Node.js stdio MCP server exposing the Enterprise API Baseplate to AI
agents. Produced by running the author's `speckit-api-to-mcp` skill
([AngusPrimeYang/skills](https://github.com/AngusPrimeYang/skills/tree/main/speckit-api-to-mcp))
stages 0–8 against this repo: Speckit constitution/rules → call guides
(`guides/`, one md per function) → this server → `dist/` → verification
against the running baseplate.

Tools (read-only first; write tools are a later batch):

| Tool | Guide | Notes |
|------|-------|-------|
| `login` | guides/login.md | JWT kept in server memory, never logged |
| `list_applications` | guides/list-applications.md | pagination + sort whitelist |
| `get_application` | guides/get-application.md | owner/ADMIN only |

API errors surface the ProblemDetail `errorCode` and `traceId` unchanged.

## Run

Start the baseplate first (`./mvnw spring-boot:run` in repo root), then:

```bash
cd mcp
npm install
npm run build   # tsc -> dist/*.mjs + dist/package.json
node dist/index.mjs
```

Environment:

- `BASEPLATE_BASE_URL` — default `http://localhost:8080`
- `BASEPLATE_MCP_PORT` — reserved for a future SSE transport, default `8895`

## Client config example (opencode-style)

```json
{
  "mcpServers": {
    "baseplate": {
      "command": "node",
      "args": ["/absolute/path/to/SpringBoot4MVP/mcp/dist/index.mjs"],
      "env": { "BASEPLATE_BASE_URL": "http://localhost:8080" }
    }
  }
}
```

Then ask the agent to call `login` (demo accounts are in the root README,
local evaluation only), `list_applications`, `get_application`.
