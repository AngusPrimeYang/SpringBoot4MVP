/**
 * HTTP client for the Enterprise API Baseplate.
 * Base URL from BASEPLATE_BASE_URL (default http://localhost:8080).
 * JWT is kept in memory only and never logged.
 */
const baseUrl = (process.env.BASEPLATE_BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");
/** Reserved for a future SSE/HTTP transport (skill stage 6). */
export const reservedPort = Number(process.env.BASEPLATE_MCP_PORT ?? 8895);
let accessToken = null;
export class ApiError extends Error {
    status;
    problem;
    constructor(status, problem) {
        super(`API error ${status} ${problem.errorCode ?? ""} ${problem.detail ?? problem.title ?? ""}`.trim() +
            (problem.traceId ? ` (traceId=${problem.traceId})` : ""));
        this.status = status;
        this.problem = problem;
        this.name = "ApiError";
    }
}
async function request(path, init = {}) {
    const headers = { "Content-Type": "application/json" };
    if (accessToken)
        headers["Authorization"] = `Bearer ${accessToken}`;
    const res = await fetch(`${baseUrl}${path}`, { ...init, headers });
    const text = await res.text();
    const body = text ? JSON.parse(text) : null;
    if (!res.ok) {
        throw new ApiError(res.status, (body ?? {}));
    }
    return body;
}
export async function login(username, password) {
    const body = (await request("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({ username, password }),
    }));
    accessToken = body.accessToken;
    // Never return or log the token itself.
    return { username: body.username, role: body.role };
}
export function isLoggedIn() {
    return accessToken !== null;
}
export async function listApplications(params) {
    const q = new URLSearchParams();
    if (params.page !== undefined)
        q.set("page", String(params.page));
    if (params.size !== undefined)
        q.set("size", String(params.size));
    if (params.sort !== undefined)
        q.set("sort", params.sort);
    if (params.ascending !== undefined)
        q.set("ascending", String(params.ascending));
    const qs = q.toString();
    return request(`/api/applications${qs ? `?${qs}` : ""}`);
}
export async function getApplication(id) {
    return request(`/api/applications/${id}`);
}
