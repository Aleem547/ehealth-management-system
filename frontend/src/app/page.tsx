"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { homeFor } from "@/lib/api";
import { useAuth } from "@/lib/auth";

// "/" just sends you to the right place: your home page, or the login page
export default function Home() {
  const { session, ready } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (ready) {
      router.replace(session ? homeFor(session.role) : "/login");
    }
  }, [ready, session, router]);

  return <p className="text-slate-500">Loading…</p>;
}