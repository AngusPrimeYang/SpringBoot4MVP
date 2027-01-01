/**
 * HTTP client for the Enterprise API Baseplate.
 * Base URL from BASEPLATE_BASE_URL (default http://localhost:8080).
 *
 * Authentication is injected through the MCP client's environment, outside
 * the model's view. There is deliberately no login tool: tool arguments are
 * filled by the model, so credentials must never pass through them.
 *
 * Preferred: BASEPLATE_TOKEN (a JWT the user obtained outside the model,
 * e.g. via curl login) used directly as the Bearer token.
 * Fallback: BASEPLATE_USERNAME + BASEPLATE_PASSWORD; the server logs in
 * itself on first use and re-logs-in automatically on 401 (token expiry).
 * Tokens/passwords are kept in memory only and never logged or returned.
 */
const baseUrl = (process.env.BASEPLATE_BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");

/** Reserved for a future SSE/HTTP transport (skill stage 6). */
export const reservedPort = Number(process.env.BASEPLATE_MCP_PORT ?? 8895);

const envToken = process.env.BASEPLATE_TOKEN?.trim() || null;
const envUsername = process.env.BASEPLATE_USERNAME?.trim() || null;
const envPassword = process.env.BASEPLATE_PASSWORD || null;

let accessToken: string | null = envToken;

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

/** Raised when no usable credentials are configured in the environment. */
export class ConfigurationError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ConfigurationError";
  }
}

const CONFIG_HINT =
  "MCP authentication is not configured. Set BASEPLATE_TOKEN (preferred), " +
  "or both BASEPLATE_USERNAME and BASEPLATE_PASSWORD, in the env block of " +
  "your MCP client config (see guides/authentication.md). Credentials are " +
  "injected via environment only; there is no login tool.";

async function rawRequest(path: string, init: RequestInit, token: string | null): Promise<unknown> {
  const headers: Record<string, string> = { "Content-Type": "application/json" };
  if (token) headers["Authorization"] = `Bearer ${token}`;
  const res = await fetch(`${baseUrl}${path}`, { ...init, headers });
  const text = await res.text();
  const body: unknown = text ? JSON.parse(text) : null;
  if (!res.ok) {
    throw new ApiError(res.status, (body ?? {}) as ProblemDetail);
  }
  return body;
}

/** Log in with the env credentials and cache the JWT in memory. Internal only. */
async function loginFromEnv(): Promise<void> {
  if (!envUsername || !envPassword) {
    throw new ConfigurationError(CONFIG_HINT);
  }
  const body = (await rawRequest(
    "/api/auth/login",
    { method: "POST", body: JSON.stringify({ username: envUsername, password: envPassword }) },
    null,
  )) as { accessToken: string };
  accessToken = body.accessToken;
}

async function request(path: string, init: RequestInit = {}, retried = false): Promise<unknown> {
  if (!accessToken) {
    if (envUsername && envPassword) {
      await loginFromEnv();
    } else {
      throw new ConfigurationError(CONFIG_HINT);
    }
  }
  try {
    return await rawRequest(path, init, accessToken);
  } catch (err) {
    // Token expired (or env token rejected): if fallback credentials are
    // configured, re-login internally once and retry. Never surface or
    // request credentials through the model.
    if (err instanceof ApiError && err.status === 401 && !retried && envUsername && envPassword) {
      accessToken = null;
      await loginFromEnv();
      return request(path, init, true);
    }
    throw err;
  }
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

export async function createApplication(params: {
  title: string;
  description?: string;
}): Promise<unknown> {
  return request("/api/applications", { method: "POST", body: JSON.stringify(params) });
}

export async function updateApplication(params: {
  id: number;
  title: string;
  description?: string;
}): Promise<unknown> {
  const { id, ...body } = params;
  return request(`/api/applications/${id}`, { method: "PUT", body: JSON.stringify(body) });
}

export async function submitApplication(id: number): Promise<unknown> {
  return request(`/api/applications/${id}/submit`, { method: "POST" });
}
