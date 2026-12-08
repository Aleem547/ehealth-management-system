"use client";

import { useCallback, useEffect, useState } from "react";
import { FinishVisitForm } from "@/components/FinishVisitForm";
import { Pulse } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import {
  addDays,
  errorMessage,
  formatDay,
  formatTime,
  hospitalDateOf,
  hospitalToday,
  mondayOf,
  startOfHospitalDay,
} from "@/lib/format";
import type { Appointment, MedicalRecord, Patient } from "@/lib/types";

export default function DoctorHome() {
  return (
    <RequireRole role="DOCTOR">
      <WeekSchedule />
    </RequireRole>
  );
}

// Day labels for the schedule: "Tuesday" and "8 December" on separate lines
const weekday = new Intl.DateTimeFormat("en-IN", { timeZone: "UTC", weekday: "long" });
const dayMonth = new Intl.DateTimeFormat("en-IN", { timeZone: "UTC", day: "numeric", month: "long" });

function weekTitle(weekStart: string, today: string): string {
  const thisWeek = mondayOf(today);
  if (weekStart === thisWeek) return "This week";
  if (weekStart === addDays(thisWeek, 7)) return "Next week";
  if (weekStart === addDays(thisWeek, -7)) return "Last week";
  return `Week of ${formatDay(weekStart)}`;
}

function WeekSchedule() {
  const { session } = useAuth();
  const today = hospitalToday();
  const [weekStart, setWeekStart] = useState(() => mondayOf(today));
  const [appointments, setAppointments] = useState<Appointment[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  // Patient details already opened, so a second click doesn't ask the backend again
  const [patients, setPatients] = useState<Record<number, Patient>>({});
  const [detailError, setDetailError] = useState<string | null>(null);
  // The visit whose record the doctor is writing, if any
  const [finishing, setFinishing] = useState<Appointment | null>(null);
  // Bumped after a record is saved, so an open medical history loads again
  const [historyVersion, setHistoryVersion] = useState(0);

  function finish(appointment: Appointment) {
    select(appointment);
    setFinishing(appointment);
  }

  const load = useCallback(async () => {
    const from = encodeURIComponent(startOfHospitalDay(weekStart));
    const to = encodeURIComponent(startOfHospitalDay(addDays(weekStart, 7)));
    try {
      const list = await api<Appointment[]>(`/doctors/${session?.doctorId}/appointments?from=${from}&to=${to}`);
      setAppointments(list);
      setError(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [session, weekStart]);

  useEffect(() => {
    load();
  }, [load]);

  // Opening a patient's details is a look at their records, so the backend
  // writes it to the audit log. We only fetch when the doctor actually asks.
  async function select(appointment: Appointment) {
    setSelectedId(appointment.id);
    setDetailError(null);
    if (patients[appointment.patientId]) {
      return;
    }
    try {
      const patient = await api<Patient>(`/patients/${appointment.patientId}`);
      setPatients((previous) => ({ ...previous, [appointment.patientId]: patient }));
    } catch (e) {
      setDetailError(errorMessage(e));
    }
  }

  // Monday to Saturday: the clinic is closed on Sunday
  const days = Array.from({ length: 6 }, (_, index) => addDays(weekStart, index));
  const selected = appointments?.find((a) => a.id === selectedId) ?? null;
  const booked = appointments?.filter((a) => a.status === "SCHEDULED").length ?? 0;

  return (
    <div className="flex flex-col gap-8">
      <header className="flex flex-wrap items-end justify-between gap-5">
        <div className="flex flex-col gap-2.5">
          <span className="eyebrow">
            {formatDay(weekStart)} – {formatDay(addDays(weekStart, 5))}
          </span>
          <h1 className="text-4xl font-light leading-[1.04] tracking-[-0.035em] sm:text-5xl">
            {weekTitle(weekStart, today)},
            <br />
            <span className="text-wave">
              {appointments === null ? "loading…" : booked === 0 ? "nothing booked." : `${booked} booked.`}
            </span>
          </h1>
        </div>
        <div className="flex gap-1 rounded-full border border-line bg-white p-1">
          <button
            onClick={() => setWeekStart(addDays(weekStart, -7))}
            aria-label="Previous week"
            className="min-h-10 min-w-10 rounded-full hover:bg-canvas"
          >
            ←
          </button>
          <button
            onClick={() => setWeekStart(mondayOf(today))}
            className="min-h-10 rounded-full bg-ocean px-5 text-sm font-medium text-white hover:bg-ink"
          >
            This week
          </button>
          <button
            onClick={() => setWeekStart(addDays(weekStart, 7))}
            aria-label="Next week"
            className="min-h-10 min-w-10 rounded-full hover:bg-canvas"
          >
            →
          </button>
        </div>
      </header>

      {error && <p className="rounded-2xl bg-red-50 px-4 py-3 text-red-700">{error}</p>}

      <div className="flex flex-wrap items-start gap-5">
        <section className="flex min-w-0 flex-[999_1_480px] flex-col overflow-hidden rounded-3xl border border-line bg-white">
          {days.map((day, index) => {
            const forDay = (appointments ?? []).filter((a) => hospitalDateOf(a.startsAt) === day);
            const isToday = day === today;
            return (
              <div
                key={day}
                className={`flex flex-wrap gap-x-6 gap-y-3 px-6 py-5 ${index > 0 ? "border-t border-line-soft" : ""} ${
                  isToday ? "bg-[#f2f9fc]" : ""
                }`}
              >
                <div className="flex w-36 flex-col pt-1">
                  <span className="flex items-center gap-2 text-lg font-light leading-tight">
                    {weekday.format(new Date(`${day}T00:00:00Z`))}
                    {isToday && (
                      <span className="rounded-full bg-ocean px-2 py-0.5 font-mono text-[10px] uppercase tracking-[0.12em] text-white">
                        Today
                      </span>
                    )}
                  </span>
                  <span className="text-sm text-muted">{dayMonth.format(new Date(`${day}T00:00:00Z`))}</span>
                </div>
                <div className="flex min-w-0 flex-1 flex-col gap-2">
                  {appointments === null ? (
                    <span className="pt-2 text-sm text-faint">Loading…</span>
                  ) : forDay.length === 0 ? (
                    <span className="pt-2 text-sm text-faint">No appointments</span>
                  ) : (
                    forDay.map((a) => (
                      <ScheduleRow
                        key={a.id}
                        appointment={a}
                        selected={a.id === selectedId}
                        onSelect={() => select(a)}
                        onComplete={() => finish(a)}
                      />
                    ))
                  )}
                </div>
              </div>
            );
          })}
        </section>

        <PatientPanel
          appointment={selected}
          patient={selected ? (patients[selected.patientId] ?? null) : null}
          error={detailError}
          onComplete={() => selected && finish(selected)}
          historyVersion={historyVersion}
        />
      </div>

      {finishing && (
        <FinishVisitForm
          key={finishing.id}
          appointment={finishing}
          onCancel={() => setFinishing(null)}
          onSaved={() => {
            setFinishing(null);
            setHistoryVersion((v) => v + 1);
            load();
          }}
        />
      )}
    </div>
  );
}

const STATUS_STYLE: Record<Appointment["status"], string> = {
  SCHEDULED: "text-[#2f8a5e]",
  COMPLETED: "text-muted",
  CANCELLED: "text-red-700 line-through",
};

function ScheduleRow({
  appointment,
  selected,
  onSelect,
  onComplete,
}: {
  appointment: Appointment;
  selected: boolean;
  onSelect: () => void;
  onComplete: () => void;
}) {
  return (
    <div
      className={`flex flex-wrap items-center gap-4 rounded-2xl border px-4 py-2.5 ${
        selected ? "border-ocean ring-4 ring-sky-100" : "border-line"
      }`}
    >
      <span className="w-14 text-xl font-light tracking-tight">{formatTime(appointment.startsAt)}</span>
      <button onClick={onSelect} className="flex min-h-11 min-w-0 flex-1 flex-col items-start justify-center text-left">
        <span className="font-medium hover:text-deep">{appointment.patientName}</span>
        {appointment.reason && <span className="truncate text-sm text-muted">{appointment.reason}</span>}
      </button>
      <span className={`font-mono text-[11px] uppercase tracking-[0.12em] ${STATUS_STYLE[appointment.status]}`}>
        {appointment.status.toLowerCase()}
      </span>
      {appointment.status === "SCHEDULED" && Date.parse(appointment.startsAt) <= Date.now() && (
        <button onClick={onComplete} className="min-h-11 rounded-full border border-line px-4 text-sm hover:border-tide">
          Finish visit
        </button>
      )}
    </div>
  );
}

// The dark panel on the right with the chosen patient's details
function PatientPanel({
  appointment,
  patient,
  error,
  onComplete,
  historyVersion,
}: {
  historyVersion: number;
  appointment: Appointment | null;
  patient: Patient | null;
  error: string | null;
  onComplete: () => void;
}) {
  const tiles = patient
    ? [
        { label: "Age", value: String(patient.age) },
        { label: "Gender", value: patient.gender.charAt(0) + patient.gender.slice(1).toLowerCase() },
        { label: "Blood group", value: patient.bloodGroup ?? "Not known" },
        { label: "Phone", value: patient.phone },
      ]
    : [];

  return (
    <aside className="flex flex-[1_1_280px] flex-col gap-5 self-start rounded-3xl bg-ocean bg-[radial-gradient(circle_at_85%_15%,#0e7490_0,transparent_55%)] p-6 text-white lg:sticky lg:top-6">
      <span className="eyebrow text-sky-200">Patient</span>

      {!appointment ? (
        <>
          <p className="font-light leading-relaxed text-sky-50">
            Choose a patient&apos;s name in the schedule to see their details here.
          </p>
          <Pulse beats={2} tone="dark" className="h-8 w-full" />
        </>
      ) : (
        <>
          <div className="flex flex-col gap-1">
            <span className="text-2xl font-light tracking-tight">{appointment.patientName}</span>
            <span className="text-sm text-sky-100">
              {formatDay(hospitalDateOf(appointment.startsAt))} · {formatTime(appointment.startsAt)}
            </span>
            {appointment.reason && <span className="mt-1 text-sm text-sky-50">“{appointment.reason}”</span>}
          </div>

          {error && <p className="rounded-xl bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
          {!patient && !error && <p className="text-sm text-sky-100">Loading details…</p>}

          {patient && (
            <dl className="grid grid-cols-2 gap-2.5">
              {tiles.map((tile) => (
                <div
                  key={tile.label}
                  className={`min-w-0 rounded-2xl bg-white/10 px-3.5 py-3 ${tile.label === "Phone" || tile.label === "Blood group" ? "col-span-2" : ""}`}
                >
                  <dt className="font-mono text-[10px] uppercase tracking-[0.12em] text-sky-200">{tile.label}</dt>
                  <dd className="mt-0.5 text-lg font-light [overflow-wrap:anywhere]">{tile.value}</dd>
                </div>
              ))}
            </dl>
          )}

          {appointment.status === "SCHEDULED" && Date.parse(appointment.startsAt) > Date.now() && (
            <SendReminder key={appointment.id} appointmentId={appointment.id} />
          )}

          <PatientHistory
            key={appointment.patientId}
            patientId={appointment.patientId}
            version={historyVersion}
          />

          {appointment.status === "SCHEDULED" && Date.parse(appointment.startsAt) <= Date.now() && (
            <button
              onClick={onComplete}
              className="min-h-12 rounded-full bg-white font-medium text-ocean hover:bg-sky-50"
            >
              Finish visit
            </button>
          )}
          <p className="text-xs leading-relaxed text-sky-100">Opening these details is recorded in the audit log.</p>
        </>
      )}
    </aside>
  );
}


// The patient's earlier visits with any doctor. Loaded only when asked: every look is audited.
function PatientHistory({ patientId, version }: { patientId: number; version: number }) {
  const [records, setRecords] = useState<MedicalRecord[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [opened, setOpened] = useState(false);

  // After a new record is saved, an already opened history loads again
  useEffect(() => {
    if (opened) {
      load();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [version]);

  async function load() {
    setOpened(true);
    setBusy(true);
    try {
      setRecords(await api<MedicalRecord[]>(`/patients/${patientId}/records`));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  if (error) {
    return <p className="rounded-xl bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>;
  }
  if (!records) {
    return (
      <button
        onClick={load}
        disabled={busy}
        className="min-h-11 rounded-full border border-white/30 text-sm hover:bg-white/10 disabled:opacity-50"
      >
        {busy ? "Loading…" : "Show medical history"}
      </button>
    );
  }
  return (
    <div className="flex flex-col gap-2">
      <span className="font-mono text-[10px] uppercase tracking-[0.12em] text-sky-200">
        Medical history · {records.length} {records.length === 1 ? "visit" : "visits"}
      </span>
      {records.length === 0 && <p className="text-sm text-sky-100">No completed visits yet.</p>}
      {records.map((r) => (
        <div key={r.appointmentId} className="rounded-2xl bg-white/10 px-3.5 py-3 text-sm">
          <div className="flex justify-between gap-2">
            <span>{formatDay(hospitalDateOf(r.startsAt))}</span>
            <span className="text-sky-100">{r.doctorName}</span>
          </div>
          {r.record?.diagnosis && <p className="mt-1 font-medium">{r.record.diagnosis}</p>}
          {r.record && r.record.prescriptions.length > 0 && (
            <p className="mt-1 text-sky-100">
              {r.record.prescriptions.map((p) => `${p.medicine} ${p.dose}`).join(" · ")}
            </p>
          )}
        </div>
      ))}
    </div>
  );
}


// A reminder sent by hand, for a visit that hasn't happened yet
function SendReminder({ appointmentId }: { appointmentId: number }) {
  const [state, setState] = useState<"idle" | "sending" | "sent">("idle");
  const [error, setError] = useState<string | null>(null);

  async function send() {
    setState("sending");
    setError(null);
    try {
      await api(`/appointments/${appointmentId}/reminders`, { method: "POST" });
      setState("sent");
    } catch (e) {
      setError(errorMessage(e));
      setState("idle");
    }
  }

  return (
    <div className="flex flex-col gap-2">
      <button
        onClick={send}
        disabled={state !== "idle"}
        className="min-h-11 rounded-full border border-white/30 text-sm hover:bg-white/10 disabled:opacity-60"
      >
        {state === "sent" ? "Reminder sent ✓" : state === "sending" ? "Sending…" : "Send reminder"}
      </button>
      {error && <p className="rounded-xl bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
    </div>
  );
}
