/**
 * Typed client for the HireFlow server API.
 *
 * Auth is HttpOnly cookies set by the server. This module never
 * reads, stores, or sends tokens: fetch sends cookies with
 * credentials: "include" and the browser adds the Origin header
 * the server checks on cookie-authenticated writes.
 */

/**
 * Default uses the same host as the website (localhost), not
 * 127.0.0.1: the session cookie is host-scoped, so mixing
 * localhost site with 127.0.0.1 API can lose the cookie between
 * email confirmation and the next request ("not signed in").
 */
const CONFIGURED_API_BASE =
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4988";

const LOCAL_HOSTS = new Set(["localhost", "127.0.0.1"]);

/**
 * Resolve the API base for this request.
 *
 * Local development: if the configured API host is localhost or
 * 127.0.0.1, rewrite it to the exact host in the address bar,
 * keeping the port. The session cookie is host-scoped, so opening
 * the site via 127.0.0.1:3000 while the API base says localhost
 * (or the reverse, or a stale .env.local) loses the cookie and
 * login appears to succeed then says "not signed in". Matching
 * the page host makes either address work.
 *
 * Production: a non-local configured host is reached through the
 * same-origin proxy in next.config.ts, so the cookies are first-party.
 */
export function apiBase(): string {
  if (typeof window === "undefined") return CONFIGURED_API_BASE;
  try {
    const url = new URL(CONFIGURED_API_BASE);
    if (!LOCAL_HOSTS.has(url.hostname)) return "";
    if (LOCAL_HOSTS.has(window.location.hostname)) {
      url.hostname = window.location.hostname;
      return url.origin;
    }
  } catch {
    // Malformed env value: fall through to the configured string,
    // fetch will surface a readable network error.
  }
  return CONFIGURED_API_BASE;
}

/**
 * Confirm the session works after login.
 * GET /me: 200 = profile exists, 404 = signed in without a
 * profile yet. Both count as signed in. One retry covers a
 * cookie that lands a beat late. Returns null when signed in,
 * otherwise the status and code of the failed check.
 */
export async function verifySession(): Promise<string | null> {
  let reason = "unknown";
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      await profileApi.me();
      return null;
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 404) return null;
        reason = `${err.status} ${err.code}`;
      }
      if (attempt === 0) {
        await new Promise((resolve) => setTimeout(resolve, 600));
      }
    }
  }
  return reason;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fields: Record<string, string>;

  constructor(
    status: number,
    code: string,
    message: string,
    fields: Record<string, string> = {},
  ) {
    super(message);
    this.status = status;
    this.code = code;
    this.fields = fields;
  }
}

interface ApiErrorBody {
  code?: string;
  message?: string;
  fields?: Record<string, string>;
}

const REQUEST_TIMEOUT_MS = 15_000;

let refreshing: Promise<boolean> | null = null;

/**
 * Renew an expired access cookie from the refresh cookie. Concurrent
 * callers share one request because refresh tokens are single-use.
 */
function refreshSession(): Promise<boolean> {
  refreshing ??= send("/api/v1/auth/refresh", { method: "POST", body: "{}" })
    .then(() => true)
    .catch(() => false)
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

async function request<T>(path: string, init: RequestInit): Promise<T> {
  try {
    return await send<T>(path, init);
  } catch (err) {
    const expired =
      err instanceof ApiError &&
      err.status === 401 &&
      !path.startsWith("/api/v1/auth/");
    if (expired && (await refreshSession())) {
      return send<T>(path, init);
    }
    throw err;
  }
}

async function send<T>(path: string, init: RequestInit): Promise<T> {
  let response: Response;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    response = await fetch(`${apiBase()}${path}`, {
      ...init,
      credentials: "include",
      signal: controller.signal,
      headers: {
        "Content-Type": "application/json",
        ...init.headers,
      },
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === "AbortError") {
      throw new ApiError(
        0,
        "timeout_error",
        "The server took too long to respond. Kindly try again.",
      );
    }
    throw new ApiError(
      0,
      "network_error",
      "Could not reach the HireFlow server. Check it is running and try again.",
    );
  } finally {
    clearTimeout(timer);
  }

  const body: unknown = await response.json().catch(() => null);
  if (!response.ok) {
    const error = (body ?? {}) as ApiErrorBody;
    throw new ApiError(
      response.status,
      error.code ?? "unknown_error",
      error.message ?? "Something went wrong. Please try again.",
      error.fields ?? {},
    );
  }
  return body as T;
}

function post<T>(path: string, payload: unknown): Promise<T> {
  return request<T>(path, { method: "POST", body: JSON.stringify(payload) });
}

export interface StatusResponse {
  status: string;
  /**
   * True when the server accepted the request. For email flows it
   * means the auth provider accepted the email for sending; inbox
   * delivery itself is never claimed as proven. Older servers may
   * omit the field, so a 2xx without it still counts as success.
   */
  success?: boolean;
}

/** Branch on success === true, tolerating older servers. */
export function isSuccess(response: StatusResponse): boolean {
  return response.success !== false;
}

/**
 * Honest email failure wording for the UI. The server already
 * sends this message; this keeps the same promise when the
 * request never reached it (network error or timeout).
 */
export function emailFailureMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.message.toLowerCase().includes("could not be delivered")) {
      return err.message;
    }
    if (
      err.code === "auth_unavailable" ||
      err.code === "rate_limited" ||
      err.code === "network_error" ||
      err.code === "timeout_error"
    ) {
      return "Your email could not be delivered. Kindly try again.";
    }
    return err.message;
  }
  return "Your email could not be delivered. Kindly try again.";
}

export interface ProfileResponse {
  id: string;
  slug: string;
  fullName: string;
  headline: string | null;
  location: string | null;
}

export const authApi = {
  login(email: string, password: string) {
    return post<StatusResponse>("/api/v1/auth/login", { email, password });
  },
  signup(email: string, password: string, fullName: string) {
    return post<StatusResponse>("/api/v1/auth/signup", {
      email,
      password,
      fullName,
    });
  },
  confirm(tokenHash: string, type: string) {
    return post<StatusResponse>("/api/v1/auth/confirm", { tokenHash, type });
  },
  forgot(email: string) {
    return post<StatusResponse>("/api/v1/auth/forgot", { email });
  },
  reset(tokenHash: string, newPassword: string) {
    return post<StatusResponse>("/api/v1/auth/reset", {
      tokenHash,
      newPassword,
    });
  },
  resend(email: string) {
    return post<StatusResponse>("/api/v1/auth/resend", { email });
  },
  logout() {
    return post<StatusResponse>("/api/v1/auth/logout", {});
  },
};

export const profileApi = {
  me() {
    return request<ProfileResponse>("/api/v1/me", { method: "GET" });
  },
};
