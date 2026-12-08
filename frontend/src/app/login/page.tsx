"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { PulseArrow } from "@/components/Pulse";
import { WelcomeShell, inputClass, submitClass } from "@/components/WelcomeShell";
import { ApiError, homeFor } from "@/lib/api";
import { useAuth } from "@/lib/auth";

export default function LoginPage() {
  const { login } = useAuth();
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setBusy(true);
    try {
      const session = await login(email, password);
      router.replace(homeFor(session.role));
    } catch (e) {
      // The backend sends the same message for a wrong email or a wrong password
      setError(e instanceof ApiError ? e.message : "Something went wrong. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <WelcomeShell step="Sign in" title="Welcome back" corner={{ href: "/register", label: "Create an account" }}>
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <label className="block">
          <span className="eyebrow">Email</span>
          <input
            type="email"
            required
            autoComplete="email"
            placeholder="you@example.com"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            className={inputClass}
          />
        </label>
        <label className="block">
          <span className="eyebrow">Password</span>
          <input
            type="password"
            required
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            className={inputClass}
          />
        </label>

        {error && <p className="rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}

        <button type="submit" disabled={busy} className={`mt-1 ${submitClass}`}>
          {busy ? "Logging in…" : "Log in"}
          {!busy && <PulseArrow className="h-3 w-5" />}
        </button>
      </form>
      <p className="mt-6 text-center text-sm text-muted">
        New patient?{" "}
        <Link href="/register" className="font-medium text-deep hover:underline">
          Create an account
        </Link>
      </p>
    </WelcomeShell>
  );
}