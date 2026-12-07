"use client";

import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { api, clearSession, loadSession, saveSession, toSession, type Session, type TokenResponse } from "./api";

// What POST /api/auth/register expects
export interface RegisterForm {
  patient: {
    firstName: string;
    lastName: string;
    dateOfBirth: string;
    gender: "MALE" | "FEMALE" | "OTHER";
    bloodGroup?: string;
    email: string;
    phone: string;
  };
  password: string;
}

interface AuthContextValue {
  session: Session | null;
  // false until we've read session storage, so pages don't redirect too early
  ready: boolean;
  login: (email: string, password: string) => Promise<Session>;
  register: (form: RegisterForm) => Promise<Session>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// Wraps the whole app, so every page can ask "who is logged in?"
export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    setSession(loadSession());
    setReady(true);
  }, []);

  const start = useCallback((response: TokenResponse) => {
    const newSession = toSession(response);
    saveSession(newSession);
    setSession(newSession);
    return newSession;
  }, []);

  const login = useCallback(
    async (email: string, password: string) => {
      clearSession();
      const response = await api<TokenResponse>("/auth/login", { method: "POST", body: { email, password } });
      return start(response);
    },
    [start],
  );

  // The backend creates the patient and the login together and returns a token,
  // so a new patient is logged in straight away
  const register = useCallback(
    async (form: RegisterForm) => {
      clearSession();
      const response = await api<TokenResponse>("/auth/register", { method: "POST", body: form });
      return start(response);
    },
    [start],
  );

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  return (
    <AuthContext.Provider value={{ session, ready, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) {
    throw new Error("useAuth must be used inside <AuthProvider>");
  }
  return value;
}