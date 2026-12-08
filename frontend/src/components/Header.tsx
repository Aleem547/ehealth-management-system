"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { homeFor, type Role } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { PulseIcon } from "./Pulse";
import { ReminderBell } from "./ReminderBell";

// Each role sees only its own pages
const LINKS: Record<Role, { href: string; label: string }[]> = {
  PATIENT: [
    { href: "/patient", label: "Home" },
    { href: "/patient/records", label: "My records" },
    { href: "/patient/doctors", label: "Find a doctor" },
    { href: "/patient/new", label: "Book a time" },
    { href: "/patient/book", label: "AI booking" },
    { href: "/patient/assistant", label: "Ask the hospital" },
  ],
  DOCTOR: [{ href: "/doctor", label: "My schedule" }],
  ADMIN: [{ href: "/admin", label: "Administration" }],
};

export function Header() {
  const { session, logout } = useAuth();
  const pathname = usePathname();
  const router = useRouter();

  function handleLogout() {
    logout();
    router.replace("/login");
  }

  const links = session ? LINKS[session.role] : [];

  return (
    <header className="mx-auto w-full max-w-6xl px-4 pt-5 sm:px-6">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-[28px] border border-line bg-white/80 py-2 pl-5 pr-2 backdrop-blur">
        <Link href={session ? homeFor(session.role) : "/login"} className="flex items-center gap-2.5 text-ink">
          <PulseIcon className="h-5 w-5 text-deep" />
          <span className="font-semibold">
            Defence General <span className="font-normal text-muted">Hospital</span>
          </span>
        </Link>

        {links.length > 0 && (
          <nav className="flex flex-wrap gap-1">
            {links.map((link) => {
              const active = pathname === link.href;
              return (
                <Link
                  key={link.href}
                  href={link.href}
                  aria-current={active ? "page" : undefined}
                  className={`inline-flex min-h-10 items-center rounded-full px-4 text-sm transition-colors ${
                    active ? "bg-ocean text-white" : "text-ink/80 hover:bg-canvas"
                  }`}
                >
                  {link.label}
                </Link>
              );
            })}
          </nav>
        )}

        {session && (
          <div className="flex items-center gap-3">
            {session.role === "PATIENT" && <ReminderBell />}
            <span className="eyebrow">{session.role}</span>
            <button
              onClick={handleLogout}
              className="inline-flex min-h-10 items-center rounded-full bg-ocean px-4 text-sm font-medium text-white hover:bg-ink"
            >
              Log out
            </button>
          </div>
        )}
      </div>
    </header>
  );
}