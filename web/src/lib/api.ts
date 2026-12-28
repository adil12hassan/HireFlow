/**
 * Typed client for the HireFlow server API.
 *
 * Auth is HttpOnly cookies set by the server. This module never
 * reads, stores, or sends tokens: fetch sends cookies with
 * credentials: "include" and the browser adds the Origin header
 * the server checks on cookie-authenticated writes.
 */

const API_BASE =
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://127.0.0.1:4988";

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

async function request<T>(path: string, init: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...init,
      credentials: "include",
      headers: {
        "Content-Type": "application/json",
        ...init.headers,
      },
    });
  } catch {
    throw new ApiError(
      0,
      "network_error",
      "Could not reach the HireFlow server. Check it is running and try again.",
    );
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
