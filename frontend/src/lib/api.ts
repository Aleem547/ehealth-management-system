// Everything the pages need to talk to the backend: the logged-in session,
// and one function that sends a request with the token and reads errors.

export type Role = "ADMIN" | "DOCTOR" | "PATIENT";

export interface Session {
  token: string;
  role: Role;
  patientId: number | null;
  doctorId: number | null;
  // Milliseconds since 1970, when the token stops working
  expiresAt: number;
}

// What POST /api/auth/login and /api/auth/register send back
export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  role: Role;
  doctorId: number | null;
  patientId: number | null;
}

// A failed request, with the message from the backend's ProblemDetail
export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

const SESSION_KEY = "ehealth.session";

// Session storage is cleared when the tab closes.
// (The most secure option would be an httpOnly cookie that JavaScript can't read.)
export function loadSession(): Session | null {
  if (typeof window === "undefined") {
    return null;
  }
  const raw = sessionStorage.getItem(SESSION_KEY);
  if (!raw) {
    return null;
  }
  const session = JSON.parse(raw) as Session;
  if (Date.now() >= session.expiresAt) {
    sessionStorage.removeItem(SESSION_KEY);
    return null;
  }
  return session;
}

export function saveSession(session: Session): void {
  sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
}

// Removes the login and everything else this app kept for the tab (e.g. chat history),
// so the next person on this computer sees nothing of it
export function clearSession(): void {
  for (const key of Object.keys(sessionStorage)) {
    if (key.startsWith("ehealth.")) {
      sessionStorage.removeItem(key);
    }
  }
}

export function toSession(response: TokenResponse): Session {
  return {
    token: response.accessToken,
    role: response.role,
    patientId: response.patientId,
    doctorId: response.doctorId,
    expiresAt: Date.now() + response.expiresInSeconds * 1000,
  };
}

// The first page each role sees after logging in
export function homeFor(role: Role): string {
  switch (role) {
    case "ADMIN":
      return "/admin";
    case "DOCTOR":
      return "/doctor";
    case "PATIENT":
      return "/patient";
  }
}

interface RequestOptions {
  method?: "GET" | "POST";
  body?: unknown;
}

// Sends a request to /api{path} and returns the JSON answer.
// Example: api<Doctor[]>("/doctors")
export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const session = loadSession();
  const headers: Record<string, string> = {};
  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  if (session) {
    headers["Authorization"] = `Bearer ${session.token}`;
  }

  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method: options.method ?? "GET",
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  } catch {
    throw new ApiError(0, "Can't reach the server. Is it running?");
  }

  // The token expired or was rejected: log out and go to the login page
  if (response.status === 401 && session) {
    clearSession();
    window.location.href = "/login";
  }

  const data = await readJson(response);

  if (!response.ok) {
    throw new ApiError(
      response.status,
      data?.detail ?? fallbackMessage(response.status),
      data?.errors ?? {},
    );
  }
  return data as T;
}

// Errors from the forwarding itself (e.g. a timeout) come back as plain text, not JSON
async function readJson(response: Response) {
  const text = await response.text();
  if (!text) {
    return null;
  }
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

function fallbackMessage(status: number): string {
  if (status === 504 || status === 500) {
    return "The server took too long or failed to answer. Please try again in a moment.";
  }
  return `Request failed (${status})`;
}