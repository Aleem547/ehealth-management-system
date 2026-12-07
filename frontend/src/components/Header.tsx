"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { homeFor } from "@/lib/api";
import { useAuth } from "@/lib/auth";

export function Header() {
  const { session, logout } = useAuth();
  const router = useRouter();

  function handleLogout() {
    logout();
    router.replace("/login");
  }

  return (
    <header className="border-b border-slate-200 bg-white">
      <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
        <Link href={session ? homeFor(session.role) : "/login"} className="font-semibold text-teal-700">
          Sunrise General Hospital
        </Link>
        {session && (
          <div className="flex items-center gap-4 text-sm">
            <span className="rounded-full bg-teal-50 px-3 py-1 text-teal-700">
              {session.role.toLowerCase()}
            </span>
            <button onClick={handleLogout} className="text-slate-600 hover:text-slate-900">
              Log out
            </button>
          </div>
        )}
      </div>
    </header>
  );
}