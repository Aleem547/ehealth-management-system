import type { ReactNode } from "react";
import Link from "next/link";
import { Pulse, PulseArrow, PulseIcon } from "./Pulse";

// Shared input and button styles for the login and register forms
export const inputClass =
  "mt-1.5 min-h-12 w-full rounded-2xl border border-line bg-white px-4 text-[15px] text-ink outline-none focus:border-tide focus:ring-4 focus:ring-sky-100";
export const submitClass =
  "inline-flex min-h-12 w-full items-center justify-center gap-2.5 rounded-full bg-ocean font-medium text-white hover:bg-ink disabled:opacity-50";

// The clinic's real rules (the same values as app.clinic in application.yaml)
const FACTS = [
  { value: "Mon–Sat", label: "Clinic days" },
  { value: "09:00–17:00", label: "Clinic hours" },
  { value: "30 min", label: "Per appointment" },
];

interface WelcomeShellProps {
  // Small label above the card title, e.g. "Sign in"
  step: string;
  title: string;
  // The pill button in the top-right corner
  corner: { href: string; label: string };
  children: ReactNode;
}

// The full-screen welcome design around the login and register forms
export function WelcomeShell({ step, title, corner, children }: WelcomeShellProps) {
  return (
    <div className="flex min-h-screen flex-col gap-10 px-6 py-7 sm:px-12">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-2.5">
          <PulseIcon className="h-6 w-6 text-tide" />
          <span className="font-semibold">
            Defence General <span className="font-normal text-muted">Hospital</span>
          </span>
        </div>
        <Link
          href={corner.href}
          className="inline-flex min-h-11 items-center gap-2.5 rounded-full border border-[#bfddea] px-5 text-sm text-ink hover:bg-white/60"
        >
          {corner.label}
          <PulseArrow className="h-3 w-5" />
        </Link>
      </header>

      <div className="flex flex-1 flex-wrap items-center gap-12">
        <section className="flex min-w-0 flex-[999_1_420px] flex-col gap-6">
          <span className="eyebrow">Patient portal · AI-assisted booking</span>
          <h1 className="text-5xl font-light leading-[0.98] tracking-[-0.035em] sm:text-7xl">
            Your care,
            <br />
            <span className="text-wave">one sentence away.</span>
          </h1>
          <p className="max-w-md text-[17px] font-light leading-relaxed text-[#3e5c6b]">
            Tell the assistant who you need to see, or pick a time yourself. Questions about the
            hospital are answered with their sources.
          </p>
          <Pulse beats={3} animate className="h-14 w-full max-w-xl" />
        </section>

        <section className="w-full max-w-md flex-[1_1_340px] rounded-3xl bg-white p-8 shadow-[0_20px_60px_-30px_rgba(12,74,110,0.35)]">
          <span className="eyebrow">{step}</span>
          <h2 className="mt-1.5 text-3xl font-light tracking-tight">{title}</h2>
          <div className="mt-6">{children}</div>
        </section>
      </div>

      <footer className="flex flex-wrap items-end gap-8 border-t border-[#cfe6ef] pt-5">
        {FACTS.map((fact) => (
          <div key={fact.label} className="flex flex-col gap-1">
            <span className="text-2xl font-light">{fact.value}</span>
            <span className="eyebrow">{fact.label}</span>
          </div>
        ))}
        <p className="ml-auto text-xs text-muted">
          A portfolio project. All patients, doctors and policies are fictional.
        </p>
      </footer>
    </div>
  );
}