export type Role = "ADMIN" | "MANAGER" | "EMPLOYEE" | "AI_SERVICE";

export interface User {
  id: string;
  username: string;
  email: string;
  full_name: string;
  is_active: boolean;
  department?: { id: string; name: string; code: string } | null;
  roles: { id: string; name: Role }[];
}

export interface ChatMessage {
  id: string;
  role: "user" | "assistant" | "system";
  content: string;
  created_at: string;
}

export interface ChatSessionSummary {
  id: string;
  title: string;
  created_at: string;
  updated_at: string;
}

export interface ChatSession extends ChatSessionSummary {
  messages: ChatMessage[];
}

export interface ChatResponse {
  session_id: string;
  message: ChatMessage;
  assistant_message: ChatMessage;
  llm_available: boolean;
  sources: string[];
}

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? "";

function getTokens() {
  return {
    access: localStorage.getItem("access_token"),
    refresh: localStorage.getItem("refresh_token"),
  };
}

export function setTokens(access: string, refresh: string) {
  localStorage.setItem("access_token", access);
  localStorage.setItem("refresh_token", refresh);
}

export function clearTokens() {
  localStorage.removeItem("access_token");
  localStorage.removeItem("refresh_token");
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  auth = true
): Promise<T> {
  const headers = new Headers(options.headers || {});
  headers.set("Content-Type", "application/json");

  if (auth) {
    const { access } = getTokens();
    if (access) headers.set("Authorization", `Bearer ${access}`);
  }

  let resp = await fetch(`${API_BASE}${path}`, { ...options, headers });

  if (resp.status === 401 && auth) {
    const refreshed = await tryRefresh();
    if (refreshed) {
      const { access } = getTokens();
      headers.set("Authorization", `Bearer ${access}`);
      resp = await fetch(`${API_BASE}${path}`, { ...options, headers });
    }
  }

  if (!resp.ok) {
    let message = `HTTP ${resp.status}`;
    try {
      const body = await resp.json();
      message = body?.error?.message || body?.detail || message;
    } catch {
      /* ignore */
    }
    throw new Error(message);
  }

  if (resp.status === 204) return undefined as T;
  return resp.json() as Promise<T>;
}

async function tryRefresh(): Promise<boolean> {
  const { refresh } = getTokens();
  if (!refresh) return false;
  try {
    const data = await request<{ access_token: string; refresh_token: string }>(
      "/api/auth/refresh",
      { method: "POST", body: JSON.stringify({ refresh_token: refresh }) },
      false
    );
    setTokens(data.access_token, data.refresh_token);
    return true;
  } catch {
    clearTokens();
    return false;
  }
}

export const api = {
  login: (username: string, password: string) =>
    request<{ access_token: string; refresh_token: string }>(
      "/api/auth/login",
      { method: "POST", body: JSON.stringify({ username, password }) },
      false
    ),
  logout: async () => {
    const { refresh } = getTokens();
    if (refresh) {
      try {
        await request("/api/auth/logout", {
          method: "POST",
          body: JSON.stringify({ refresh_token: refresh }),
        });
      } catch {
        /* ignore */
      }
    }
    clearTokens();
  },
  me: () => request<User>("/api/users/me"),
  chat: (message: string, sessionId?: string) =>
    request<ChatResponse>("/api/chat", {
      method: "POST",
      body: JSON.stringify({ message, session_id: sessionId || null }),
    }),
  sessions: () => request<ChatSessionSummary[]>("/api/chat/sessions"),
  session: (id: string) => request<ChatSession>(`/api/chat/sessions/${id}`),
  health: () =>
    request<{
      status: string;
      phase: string;
      llm_reachable: boolean;
      llm_provider: string;
    }>("/health", {}, false),
};
