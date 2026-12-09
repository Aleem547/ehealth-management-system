"use client";

import { Suspense, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Pulse, PulseArrow } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { addDays, errorMessage, formatDateTime, formatDay, formatTime, hospitalToday } from "@/lib/format";
import type { Appointment, Doctor, Page } from "@/lib/types";

// How many days ahead the day picker shows (the backend allows up to 30)
const DAYS_SHOWN = 21;

// What GET /api/doctors/{id}/free-slots sends back (FreeSlot.java)
interface FreeSlot {
  startsAt: string;
  endsAt: string;
  localTime: string;
}

type Step = 1 | 2 | 3 | 4;
const STEPS: { step: Step; label: string }[] = [
  { step: 1, label: "Doctor" },
  { step: 2, label: "Day" },
  { step: 3, label: "Time" },
  { step: 4, label: "Confirm" },
];

const weekdayShort = new Intl.DateTimeFormat("en-IN", { timeZone: "UTC", weekday: "short" });
const dayNumber = new Intl.DateTimeFormat("en-IN", { timeZone: "UTC", day: "numeric" });
const monthShort = new Intl.DateTimeFormat("en-IN", { timeZone: "UTC", month: "short" });

export default function NewAppointmentPage() {
  return (
    <RequireRole role="PATIENT">
      {/* useSearchParams needs a Suspense boundary, or Next.js refuses to pre-render the page */}
      <Suspense fallback={<p className="text-muted">Loading…</p>}>
        <BookingFlow />
      </Suspense>
    </RequireRole>
  );
}

// Booking without the AI, in four steps: doctor, day, time, confirm
function BookingFlow() {
  const { session } = useAuth();
  const today = hospitalToday();

  // The doctor finder links here as /patient/new?doctor=12: start at "pick a day" for that doctor.
  // useSearchParams, not window.location: during an in-app link click the page is drawn
  // before the address bar changes, so window.location would still show the old address.
  const searchParams = useSearchParams();
  const [preselected] = useState(() => {
    const id = Number(searchParams.get("doctor"));
    return Number.isInteger(id) && id > 0 ? id : null;
  });
  const [step, setStep] = useState<Step>(preselected ? 2 : 1);
  const [doctors, setDoctors] = useState<Doctor[] | null>(null);
  const [specialization, setSpecialization] = useState("");
  const [doctorId, setDoctorId] = useState<number | null>(preselected);
  const [date, setDate] = useState<string | null>(null);
  const [slots, setSlots] = useState<FreeSlot[] | null>(null);
  const [chosen, setChosen] = useState<FreeSlot | null>(null);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [booked, setBooked] = useState<Appointment | null>(null);
  // Bumped to load the free times again, e.g. after someone else took a slot
  const [reloadKey, setReloadKey] = useState(0);

  // All doctors once. The backend caps a page at 100, plenty for one hospital.
  useEffect(() => {
    api<Page<Doctor>>("/doctors?size=100")
      .then((page) => setDoctors(page.content))
      .catch((e) => setError(errorMessage(e)));
  }, []);

  // Free times for the chosen doctor and day
  useEffect(() => {
    if (doctorId === null || date === null) {
      return;
    }
    let cancelled = false;
    api<FreeSlot[]>(`/doctors/${doctorId}/free-slots?date=${date}`)
      .then((result) => {
        if (!cancelled) setSlots(result);
      })
      .catch((e) => {
        if (!cancelled) setError(errorMessage(e));
      });
    // If the patient clicks quickly, ignore answers for an old choice
    return () => {
      cancelled = true;
    };
  }, [doctorId, date, reloadKey]);

  const specializations = useMemo(
    () => [...new Set((doctors ?? []).map((d) => d.specialization))].sort(),
    [doctors],
  );
  const shownDoctors = (doctors ?? []).filter((d) => !specialization || d.specialization === specialization);
  const doctor = doctors?.find((d) => d.id === doctorId) ?? null;
  const days = useMemo(() => Array.from({ length: DAYS_SHOWN }, (_, i) => addDays(today, i)), [today]);

  function chooseDoctor(id: number) {
    setDoctorId(id);
    setSlots(null);
    setChosen(null);
    setError(null);
    setStep(2);
  }

  function chooseDate(value: string) {
    setDate(value);
    setSlots(null);
    setChosen(null);
    setError(null);
    setStep(3);
  }

  async function book() {
    if (!session?.patientId || doctorId === null || !chosen) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const appointment = await api<Appointment>("/appointments", {
        method: "POST",
        body: {
          patientId: session.patientId,
          doctorId,
          startsAt: chosen.startsAt,
          durationMinutes: Math.round((Date.parse(chosen.endsAt) - Date.parse(chosen.startsAt)) / 60_000),
          reason: reason.trim() || null,
        },
      });
      setBooked(appointment);
    } catch (e) {
      // Most likely someone booked this time a moment ago: back to the times, freshly loaded
      setError(errorMessage(e));
      setChosen(null);
      setSlots(null);
      setReloadKey((key) => key + 1);
      setStep(3);
    } finally {
      setBusy(false);
    }
  }

  function startOver() {
    setBooked(null);
    setDoctorId(null);
    setDate(null);
    setChosen(null);
    setSlots(null);
    setReason("");
    setStep(1);
  }

  if (booked) {
    return <BookedCard appointment={booked} onAnother={startOver} />;
  }

  return (
    <div className="flex flex-col gap-8">
      {/* The heartbeat stepper: one beat per step, coloured up to the current one */}
      <section className="mx-auto flex w-full max-w-3xl flex-col gap-2">
        <Pulse beats={4} done={step} className="h-10 w-full" />
        <div className="grid grid-cols-4 text-center">
          {STEPS.map((s) => (
            <button
              key={s.step}
              onClick={() => setStep(s.step)}
              disabled={s.step > step}
              className={`font-mono text-[11px] uppercase tracking-[0.12em] disabled:cursor-default ${
                s.step === step ? "text-ink" : s.step < step ? "text-muted hover:text-ink" : "text-faint"
              }`}
            >
              0{s.step} {s.label}
            </button>
          ))}
        </div>
      </section>

      <div className="mx-auto flex w-full max-w-5xl flex-wrap items-start gap-5">
        <section className="flex min-w-0 flex-[999_1_480px] flex-col gap-6 rounded-3xl border border-line bg-white p-6 sm:p-8">
          {error && <p className="rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}

          {step === 1 && (
            <>
              <StepTitle number={1} text="Choose a doctor" />
              <div className="flex flex-wrap gap-2">
                {["", ...specializations].map((s) => (
                  <button
                    key={s || "all"}
                    onClick={() => setSpecialization(s)}
                    className={`min-h-10 rounded-full px-4 text-sm ${
                      specialization === s ? "bg-ocean text-white" : "border border-line bg-[#f6fbfd] hover:border-tide"
                    }`}
                  >
                    {s || "All"}
                  </button>
                ))}
              </div>
              {!doctors ? (
                <p className="text-sm text-muted">Loading doctors…</p>
              ) : (
                <div className="grid gap-3 sm:grid-cols-2">
                  {shownDoctors.map((d) => (
                    <button
                      key={d.id}
                      onClick={() => chooseDoctor(d.id)}
                      className={`flex flex-col gap-1 rounded-2xl border px-5 py-4 text-left transition-colors ${
                        d.id === doctorId ? "border-ocean ring-4 ring-sky-100" : "border-line hover:border-tide"
                      }`}
                    >
                      <span className="text-lg tracking-tight">
                        Dr. {d.firstName} {d.lastName}
                      </span>
                      <span className="eyebrow">{d.specialization}</span>
                    </button>
                  ))}
                </div>
              )}
            </>
          )}

          {step === 2 && (
            <>
              <StepTitle number={2} text="Pick a day" />
              <div className="grid grid-cols-4 gap-2 sm:grid-cols-7">
                {days.map((d) => {
                  const sunday = new Date(`${d}T00:00:00Z`).getUTCDay() === 0;
                  const when = new Date(`${d}T00:00:00Z`);
                  return (
                    <button
                      key={d}
                      onClick={() => chooseDate(d)}
                      disabled={sunday}
                      aria-label={sunday ? `${formatDay(d)}, closed` : formatDay(d)}
                      className={`flex min-h-20 flex-col items-center justify-center rounded-2xl border transition-colors ${
                        d === date
                          ? "border-ocean bg-white ring-4 ring-sky-100"
                          : sunday
                            ? "border-line-soft bg-[#f3f8fb] text-faint"
                            : "border-line bg-[#f6fbfd] hover:border-tide"
                      }`}
                    >
                      <span className="font-mono text-[10px] uppercase tracking-[0.12em] text-muted">
                        {sunday ? "Closed" : weekdayShort.format(when)}
                      </span>
                      <span className="text-2xl font-light">{dayNumber.format(when)}</span>
                      <span className="text-[11px] text-muted">{monthShort.format(when)}</span>
                    </button>
                  );
                })}
              </div>
              <BackLink onClick={() => setStep(1)} />
            </>
          )}

          {step === 3 && date && (
            <>
              <StepTitle number={3} text={`Times on ${formatDay(date)}`} />
              {!slots ? (
                <p className="text-sm text-muted">Loading free times…</p>
              ) : slots.length === 0 ? (
                <p className="text-muted">
                  No free times left on this day. Please go back and pick another day.
                </p>
              ) : (
                <div className="grid grid-cols-3 gap-2 sm:grid-cols-4">
                  {slots.map((slot) => (
                    <button
                      key={slot.startsAt}
                      onClick={() => setChosen(slot)}
                      className={`min-h-12 rounded-full border text-[15px] transition-colors ${
                        chosen?.startsAt === slot.startsAt
                          ? "border-ocean bg-white ring-4 ring-sky-100"
                          : "border-line bg-[#f6fbfd] hover:border-tide"
                      }`}
                    >
                      {formatTime(slot.startsAt)}
                    </button>
                  ))}
                </div>
              )}
              <p className="text-sm text-muted">Only free times are shown. Each appointment is 30 minutes.</p>
              <div className="flex items-center justify-between">
                <BackLink onClick={() => setStep(2)} />
                <button
                  onClick={() => setStep(4)}
                  disabled={!chosen}
                  className="inline-flex min-h-12 items-center gap-2.5 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink disabled:opacity-40"
                >
                  Continue
                  <PulseArrow className="h-3 w-5" />
                </button>
              </div>
            </>
          )}

          {step === 4 && doctor && chosen && (
            <>
              <StepTitle number={4} text="Check and confirm" />
              <p className="text-lg font-light">
                Dr. {doctor.firstName} {doctor.lastName} · {formatDateTime(chosen.startsAt)}
              </p>
              <label className="block">
                <span className="eyebrow">Reason for the visit · optional</span>
                <textarea
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  maxLength={500}
                  rows={3}
                  placeholder="e.g. Knee pain after running"
                  className="mt-1.5 w-full rounded-2xl border border-line px-4 py-3 outline-none focus:border-tide focus:ring-4 focus:ring-sky-100"
                />
              </label>
              <div className="flex items-center justify-between">
                <BackLink onClick={() => setStep(3)} />
                <button
                  onClick={book}
                  disabled={busy}
                  className="inline-flex min-h-12 items-center gap-2.5 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink disabled:opacity-50"
                >
                  {busy ? "Booking…" : "Book appointment"}
                  {!busy && <PulseArrow className="h-3 w-5" />}
                </button>
              </div>
            </>
          )}
        </section>

        <Summary
          doctor={doctor}
          day={date ? formatDay(date) : null}
          time={chosen ? `${formatTime(chosen.startsAt)} · 30 min` : null}
        />
      </div>

      <p className="text-center text-sm text-muted">
        Prefer to just say what you need?{" "}
        <Link href="/patient/care" className="text-deep hover:underline">
          Book with the AI assistant
        </Link>
      </p>
    </div>
  );
}

function StepTitle({ number, text }: { number: number; text: string }) {
  return (
    <h1 className="flex items-baseline gap-3.5 text-2xl font-light tracking-tight sm:text-3xl">
      <span className="text-4xl">0{number}</span>
      {text}
    </h1>
  );
}

function BackLink({ onClick }: { onClick: () => void }) {
  return (
    <button onClick={onClick} className="min-h-11 self-start text-sm text-[#2f4d5c] hover:text-ink">
      ← Back
    </button>
  );
}

// The card on the right that fills in as the patient chooses
function Summary({ doctor, day, time }: { doctor: Doctor | null; day: string | null; time: string | null }) {
  const rows = [
    { label: "Doctor", value: doctor ? `Dr. ${doctor.firstName} ${doctor.lastName}` : null },
    { label: "Specialty", value: doctor?.specialization ?? null },
    { label: "Day", value: day },
    { label: "Time", value: time },
  ];
  return (
    <aside className="flex flex-[1_1_280px] flex-col rounded-3xl border border-line bg-white/70 px-6 py-5">
      <span className="pb-2 font-semibold">Your appointment</span>
      {rows.map((row) => (
        <div key={row.label} className="flex justify-between gap-3 border-b border-line-soft py-3">
          <span className="eyebrow">{row.label}</span>
          <span className={`text-right text-sm ${row.value ? "" : "text-faint"}`}>{row.value ?? "—"}</span>
        </div>
      ))}
      <p className="mt-4 text-xs leading-relaxed text-muted">Nothing is booked until you press Book appointment.</p>
    </aside>
  );
}

function BookedCard({ appointment, onAnother }: { appointment: Appointment; onAnother: () => void }) {
  return (
    <div className="mx-auto flex w-full max-w-xl flex-col gap-5 rounded-3xl border border-line bg-white p-8 text-center">
      <Pulse beats={4} className="h-10 w-full" />
      <span className="eyebrow">Booked</span>
      <h1 className="text-3xl font-light tracking-tight">Your visit is booked.</h1>
      <p className="text-muted">
        {appointment.doctorName} · {formatDateTime(appointment.startsAt)}
      </p>
      <div className="flex flex-wrap justify-center gap-3">
        <Link
          href="/patient"
          className="inline-flex min-h-12 items-center gap-2.5 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink"
        >
          See my appointments
          <PulseArrow className="h-3 w-5" />
        </Link>
        <button onClick={onAnother} className="min-h-12 rounded-full border border-line px-6 hover:border-tide">
          Book another
        </button>
      </div>
    </div>
  );
}
