"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Pulse, PulseArrow } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { addDays, errorMessage, formatDay, formatTime, hospitalDateOf, hospitalToday } from "@/lib/format";
import type { Appointment, Page } from "@/lib/types";

export default function PatientHome() {
  return (
    <RequireRole role="PATIENT">
      <PatientDashboard />
    </RequireRole>
  );
}

// The hour on the hospital's clock (0–23), whatever the visitor's computer says
const hourFormat = new Intl.DateTimeFormat("en-GB", { timeZone: "Asia/Kolkata", hour: "numeric", hourCycle: "h23" });

function greeting(): string {
  const hour = Number(hourFormat.format(new Date()));
  if (hour < 12) return "Good morning";
  if (hour < 17) return "Good afternoon";
  return "Good evening";
}

function visits(count: number): string {
  return count === 1 ? "1 visit" : `${count} visits`;
}

// "2 visits tomorrow." / "Next visit on Friday, 11 December." / "Nothing booked yet."
function summary(upcoming: Appointment[]): string {
  const today = hospitalToday();
  const tomorrow = addDays(today, 1);
  const onDay = (day: string) => upcoming.filter((a) => hospitalDateOf(a.startsAt) === day).length;

  if (onDay(today) > 0) return `${visits(onDay(today))} today.`;
  if (onDay(tomorrow) > 0) return `${visits(onDay(tomorrow))} tomorrow.`;
  if (upcoming.length > 0) return `Next visit on ${formatDay(hospitalDateOf(upcoming[0].startsAt))}.`;
  return "Nothing booked yet.";
}

function minutes(appointment: Appointment): number {
  return Math.round((Date.parse(appointment.endsAt) - Date.parse(appointment.startsAt)) / 60_000);
}

function PatientDashboard() {
  const { session } = useAuth();
  const [appointments, setAppointments] = useState<Appointment[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const page = await api<Page<Appointment>>(`/patients/${session?.patientId}/appointments?size=50`);
      setAppointments(page.content);
      setError(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [session]);

  useEffect(() => {
    load();
  }, [load]);

  async function cancel(appointment: Appointment) {
    if (!window.confirm(`Cancel your appointment with ${appointment.doctorName}?`)) {
      return;
    }
    try {
      await api(`/appointments/${appointment.id}/cancel`, { method: "POST" });
      await load();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  if (!appointments) {
    return error ? <ErrorNote message={error} /> : <p className="text-muted">Loading…</p>;
  }

  const now = Date.now();
  const upcoming = appointments
    .filter((a) => a.status === "SCHEDULED" && Date.parse(a.startsAt) > now)
    .sort((a, b) => a.startsAt.localeCompare(b.startsAt));
  const past = appointments
    .filter((a) => !upcoming.includes(a))
    .sort((a, b) => b.startsAt.localeCompare(a.startsAt));
  const next = upcoming[0];
  // Every appointment carries the patient's name, so we don't need a separate request for it
  const firstName = appointments[0]?.patientName.split(" ")[0];

  return (
    <div className="flex flex-col gap-9">
      <section className="flex flex-col gap-3 pt-2">
        <span className="eyebrow">{formatDay(hospitalToday())}</span>
        <h1 className="text-4xl font-light leading-[1.02] tracking-[-0.035em] sm:text-6xl">
          {greeting()}
          {firstName ? `, ${firstName}.` : "."}
          <br />
          <span className="text-wave">{summary(upcoming)}</span>
        </h1>
      </section>

      {error && <ErrorNote message={error} />}

      <section className="grid gap-4 md:grid-cols-3">
        {next ? <NextAppointmentCard appointment={next} /> : <NothingBookedCard />}
        <div className="flex flex-col gap-4">
          <ShortcutCard href="/patient/care" label="AI booking" text="Book in one sentence" />
          <ShortcutCard href="/patient/care" label="AI booking · questions" text="Visiting hours, pharmacy, app help" />
        </div>
      </section>

      {upcoming.length > 0 && (
        <section className="flex flex-col">
          <div className="flex items-baseline justify-between">
            <h2 className="text-2xl font-light tracking-tight">Coming up</h2>
            <Link href="/patient/new" className="text-sm text-deep hover:underline">
              Book a time →
            </Link>
          </div>
          <ul>
            {upcoming.map((a) => (
              <AppointmentRow key={a.id} appointment={a} onCancel={() => cancel(a)} />
            ))}
          </ul>
        </section>
      )}

      {past.length > 0 && (
        <section className="flex flex-col">
          <h2 className="text-xl font-light tracking-tight text-muted">Past and cancelled</h2>
          <ul>
            {past.map((a) => (
              <AppointmentRow key={a.id} appointment={a} />
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

function NextAppointmentCard({ appointment }: { appointment: Appointment }) {
  return (
    <div className="flex min-h-56 flex-col gap-5 rounded-3xl bg-ocean bg-[radial-gradient(circle_at_85%_20%,#0e7490_0,transparent_50%)] p-7 text-white md:col-span-2">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="flex flex-col gap-1.5">
          <span className="eyebrow text-sky-200">Next appointment</span>
          <span className="text-3xl font-light tracking-tight">{appointment.doctorName}</span>
          <span className="text-sm text-sky-50">{formatDay(hospitalDateOf(appointment.startsAt))}</span>
        </div>
        <div className="text-right">
          <span className="block text-5xl font-light leading-none tracking-[-0.03em]">{formatTime(appointment.startsAt)}</span>
          <span className="eyebrow text-sky-200">{minutes(appointment)} min</span>
        </div>
      </div>
      <Pulse beats={2} tone="dark" className="mt-auto h-10 w-full" />
    </div>
  );
}

function NothingBookedCard() {
  return (
    <div className="flex min-h-56 flex-col justify-between gap-5 rounded-3xl border border-line bg-white p-7 md:col-span-2">
      <div className="flex flex-col gap-1.5">
        <span className="eyebrow">Next appointment</span>
        <span className="text-3xl font-light tracking-tight">Nothing booked yet</span>
        <span className="text-sm text-muted">Choose a doctor and a time, or ask the AI assistant.</span>
      </div>
      <Link
        href="/patient/new"
        className="inline-flex min-h-12 items-center gap-2.5 self-start rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink"
      >
        Book a time
        <PulseArrow className="h-3 w-5" />
      </Link>
    </div>
  );
}

function ShortcutCard({ href, label, text }: { href: string; label: string; text: string }) {
  return (
    <Link
      href={href}
      className="flex flex-1 flex-col gap-1.5 rounded-3xl border border-line bg-white p-6 transition-colors hover:border-tide"
    >
      <span className="eyebrow text-deep">{label}</span>
      <span className="text-xl tracking-tight">{text} →</span>
    </Link>
  );
}

const STATUS_STYLE: Record<Appointment["status"], string> = {
  SCHEDULED: "text-[#2f8a5e]",
  COMPLETED: "text-muted",
  CANCELLED: "text-red-700",
};

function AppointmentRow({ appointment, onCancel }: { appointment: Appointment; onCancel?: () => void }) {
  const faded = !onCancel;
  // Still "SCHEDULED" in the database because the doctor hasn't marked it completed,
  // but its time has passed: show that honestly instead of "scheduled"
  const ended = appointment.status === "SCHEDULED" && Date.parse(appointment.startsAt) <= Date.now();
  return (
    <li className="flex flex-wrap items-center gap-5 border-b border-line px-1 py-4">
      <span className={`w-20 text-2xl font-light tracking-tight ${faded ? "text-muted" : ""}`}>
        {formatTime(appointment.startsAt)}
      </span>
      <div className="flex min-w-48 flex-1 flex-col">
        <span className="font-medium">{appointment.doctorName}</span>
        <span className="text-sm text-muted">
          {formatDay(hospitalDateOf(appointment.startsAt))}
          {appointment.reason && ` · ${appointment.reason}`}
        </span>
      </div>
      <span className={`font-mono text-[11px] uppercase tracking-[0.12em] ${ended ? "text-muted" : STATUS_STYLE[appointment.status]}`}>
        {ended ? "ended" : appointment.status.toLowerCase()}
      </span>
      {onCancel && (
        <button
          onClick={onCancel}
          className="min-h-11 rounded-full border border-line bg-white px-4 text-sm text-red-700 hover:border-red-300"
        >
          Cancel
        </button>
      )}
    </li>
  );
}

function ErrorNote({ message }: { message: string }) {
  return <p className="rounded-2xl bg-red-50 px-4 py-3 text-red-700">{message}</p>;
}