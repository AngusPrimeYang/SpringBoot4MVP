/**
 * HTTP client for the Enterprise API Baseplate.
 * Base URL from BASEPLATE_BASE_URL (default http://localhost:8080).
 * JWT is kept in memory only and never logged.
 */
const baseUrl = (process.env.BASEPLATE_BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");

/** Reserved for a future SSE/HTTP transport (skill stage 6). */
export const reservedPort = Number(process.env.BASEPLATE_MCP_PORT ?? 8895);

let accessToken: string | null = null;

export interface ProblemDetail {
  title?: string;
  detail?: string;
  status?: number;
  errorCode?: string;
  traceId?: string;
  [key: string]: unknown;
}

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly problem: ProblemDetail,
  ) {
    super(
      `API error ${status} ${problem.errorCode ?? ""} ${problem.detail ?? problem.title ?? ""}`.trim() +
        (problem.traceId ? ` (traceId=${problem.traceId})` : ""),
    );
    this.name = "ApiError";
  }
}

async function request(path: string, init: RequestInit = {}): Promise<unknown> {
  const headers: Record<string, string> = { "Content-Type": "application/json" };
  if (accessToken) headers["Authorization"] = `Bearer ${accessToken}`;
  const res = await fetch(`${baseUrl}${path}`, { ...init, headers });
  const text = await res.text();
  const body: unknown = text ? JSON.parse(text) : null;
  if (!res.ok) {
    throw new ApiError(res.status, (body ?? {}) as ProblemDetail);
  }
  return body;
}

export async function login(username: string, password: string): Promise<{ username: string; role: string }> {
  const body = (await request("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ username, password }),
  })) as { accessToken: string; username: string; role: string };
  accessToken = body.accessToken;
  // Never return or log the token itself.
  return { username: body.username, role: body.role };
}

export function isLoggedIn(): boolean {
  return accessToken !== null;
}

export async function listApplications(params: {
  page?: number;
  size?: number;
  sort?: string;
  ascending?: boolean;
}): Promise<unknown> {
  const q = new URLSearchParams();
  if (params.page !== undefined) q.set("page", String(params.page));
  if (params.size !== undefined) q.set("size", String(params.size));
  if (params.sort !== undefined) q.set("sort", params.sort);
  if (params.ascending !== undefined) q.set("ascending", String(params.ascending));
  const qs = q.toString();
  return request(`/api/applications${qs ? `?${qs}` : ""}`);
}

export async function getApplication(id: number): Promise<unknown> {
  return request(`/api/applications/${id}`);
}
