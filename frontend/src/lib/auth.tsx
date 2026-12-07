"use client";

import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { api, clearSession, loadSession, saveSession, toSession, type Session, type TokenResponse } from "./api";

interface AuthContextValue {
  session: Session | null;
  // false until we've read session storage, so pages don't redirect too early
  ready: boolean;
  login: (email: string, password: string) => Promise<Session>;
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

  const login = useCallback(async (email: string, password: string) => {
    clearSession();
    const response = await api<TokenResponse>("/auth/login", {
      method: "POST",
      body: { email, password },
    });
    const newSession = toSession(response);
    saveSession(newSession);
    setSession(newSession);
    return newSession;
  }, []);

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  return (
    <AuthContext.Provider value={{ session, ready, login, logout }}>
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