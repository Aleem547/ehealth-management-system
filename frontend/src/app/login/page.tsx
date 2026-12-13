"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { PulseArrow } from "@/components/Pulse";
import { WelcomeShell, inputClass, submitClass } from "@/components/WelcomeShell";
import { ApiError, homeFor } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { demoLogins, demoLoginsEnabled, type DemoLogin } from "@/lib/demo";

export default function LoginPage() {
  const { login } = useAuth();
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  // The form and the demo buttons share one sign-in path
  async function signIn(withEmail: string, withPassword: string) {
    setError(null);
    setBusy(true);
    try {
      const session = await login(withEmail, withPassword);
      router.replace(homeFor(session.role));
    } catch (e) {
      // The backend sends the same message for a wrong email or a wrong password
      setError(e instanceof ApiError ? e.message : "Something went wrong. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    signIn(email, password);
  }

  function tryDemo(demo: DemoLogin) {
    // Show the account being used, so visitors see it's an ordinary login
    setEmail(demo.email);
    setPassword(demo.password);
    signIn(demo.email, demo.password);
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

      {demoLoginsEnabled && (
        <section className="mt-6 rounded-3xl border border-line bg-white/70 p-4">
          <p className="eyebrow">Just looking around?</p>
          <p className="mt-1 text-sm text-muted">Open the demo with one click. Everything in it is fictional.</p>
          <div className="mt-3 flex flex-col gap-2">
            {demoLogins.map((demo) => (
              <button
                key={demo.email}
                type="button"
                disabled={busy}
                onClick={() => tryDemo(demo)}
                className="flex items-center justify-between gap-3 rounded-2xl border border-line bg-white px-4 py-3 text-left hover:border-tide disabled:opacity-50"
              >
                <span>
                  <span className="block font-medium text-deep">{demo.label}</span>
                  <span className="block text-xs text-muted">{demo.hint}</span>
                </span>
                <PulseArrow className="h-3 w-5 shrink-0 text-deep" />
              </button>
            ))}
          </div>
        </section>
      )}

      <p className="mt-6 text-center text-sm text-muted">
        New patient?{" "}
        <Link href="/register" className="font-medium text-deep hover:underline">
          Create an account
        </Link>
      </p>
    </WelcomeShell>
  );
}