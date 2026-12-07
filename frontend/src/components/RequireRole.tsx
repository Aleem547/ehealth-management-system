"use client";

import { useEffect, type ReactNode } from "react";
import { useRouter } from "next/navigation";
import { homeFor, type Role } from "@/lib/api";
import { useAuth } from "@/lib/auth";

// Shows a page only to the right role; everyone else is sent elsewhere.
// This is for convenience only: the backend checks every request anyway.
export function RequireRole({ role, children }: { role: Role; children: ReactNode }) {
  const { session, ready } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (!ready) {
      return;
    }
    if (!session) {
      router.replace("/login");
    } else if (session.role !== role) {
      router.replace(homeFor(session.role));
    }
  }, [ready, session, role, router]);

  if (!ready || !session || session.role !== role) {
    return <p className="p-8 text-slate-500">Loading…</p>;
  }
  return <>{children}</>;
}