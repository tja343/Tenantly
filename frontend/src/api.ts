import type { AuthResponse, CursorPage, CrmObject } from "./types";

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
  }
}

let accessToken: string | null = null;
let refreshToken: string | null = sessionStorage.getItem(
  "tenantly.refreshToken",
);
let onUnauthorized: (() => void) | null = null;
let refreshInFlight: Promise<boolean> | null = null;

export function setSession(auth: AuthResponse | null) {
  accessToken = auth?.accessToken ?? null;
  refreshToken = auth?.refreshToken ?? null;
  if (refreshToken)
    sessionStorage.setItem("tenantly.refreshToken", refreshToken);
  else sessionStorage.removeItem("tenantly.refreshToken");
}

export function getRefreshToken() {
  return refreshToken;
}
export function onSessionExpired(callback: () => void) {
  onUnauthorized = callback;
}

async function rotateToken(): Promise<boolean> {
  if (!refreshToken) return false;
  if (!refreshInFlight) {
    refreshInFlight = fetch("/api/v1/auth/refresh", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken }),
    })
      .then(async (response) => {
        if (!response.ok) return false;
        const auth: AuthResponse = await response.json();
        setSession(auth);
        return true;
      })
      .catch(() => false)
      .finally(() => {
        refreshInFlight = null;
      });
  }
  return refreshInFlight;
}

export async function request<T>(
  path: string,
  init: RequestInit = {},
  retry = true,
): Promise<T> {
  const headers = new Headers(init.headers);
  if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
  if (!(init.body instanceof FormData) && init.body != null)
    headers.set("Content-Type", "application/json");
  let response = await fetch(path, { ...init, headers });
  if (response.status === 401 && retry && (await rotateToken())) {
    headers.set("Authorization", `Bearer ${accessToken}`);
    response = await fetch(path, { ...init, headers });
  }
  if (response.status === 401) {
    onUnauthorized?.();
  }
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const body = await response.json();
      message = body.message ?? body.error ?? message;
    } catch {
      /* response has no JSON body */
    }
    throw new ApiError(message, response.status);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

export const api = {
  login: (tenantSlug: string, email: string, password: string) =>
    request<AuthResponse>(
      "/api/v1/auth/login",
      {
        method: "POST",
        body: JSON.stringify({ tenantSlug, email, password }),
      },
      false,
    ),
  me: () => request<AuthResponse["user"]>("/api/v1/auth/me"),
  logout: () =>
    request<void>(
      "/api/v1/auth/logout",
      { method: "POST", body: JSON.stringify({ refreshToken }) },
      false,
    ),
  list: <T>(resource: CrmObject, params: Record<string, string> = {}) => {
    const query = new URLSearchParams(params);
    return request<CursorPage<T>>(
      `/api/v1/${resource}${query.size ? `?${query}` : ""}`,
    );
  },
  get: <T>(resource: CrmObject, id: string) =>
    request<T>(`/api/v1/${resource}/${id}`),
  create: <T>(resource: CrmObject, body: unknown) =>
    request<T>(`/api/v1/${resource}`, {
      method: "POST",
      body: JSON.stringify(body),
    }),
  update: <T>(resource: CrmObject, id: string, body: unknown) =>
    request<T>(`/api/v1/${resource}/${id}`, {
      method: "PUT",
      body: JSON.stringify(body),
    }),
  remove: (resource: CrmObject, id: string) =>
    request<void>(`/api/v1/${resource}/${id}`, { method: "DELETE" }),
};
