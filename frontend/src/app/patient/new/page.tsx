"use client";

import { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { PatientNav } from "@/components/PatientNav";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { addDays, errorMessage, formatDateTime, formatDay, formatTime, hospitalToday } from "@/lib/format";
import type { Appointment, Doctor, Page } from "@/lib/types";

// The same limit as the backend's app.clinic.max-days-ahead
const MAX_DAYS_AHEAD = 30;

// What GET /api/doctors/{id}/free-slots sends back (FreeSlot.java)
interface FreeSlot {
  startsAt: string;
  endsAt: string;
  localTime: string;
}

export default function NewAppointmentPage() {
  return (
    <RequireRole role="PATIENT">
      <PatientNav />
      <BookingForm />
    </RequireRole>
  );
}

// Booking without the AI: choose a doctor, a day and a free time yourself
function BookingForm() {
  const { session } = useAuth();
  const today = hospitalToday();

  const [doctors, setDoctors] = useState<Doctor[] | null>(null);
  const [specialization, setSpecialization] = useState("");
  const [doctorId, setDoctorId] = useState<number | null>(null);
  const [date, setDate] = useState(today);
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
    if (doctorId === null) {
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
  const shownDoctors = useMemo(
    () => (doctors ?? []).filter((d) => !specialization || d.specialization === specialization),
    [doctors, specialization],
  );
  const doctor = doctors?.find((d) => d.id === doctorId) ?? null;

  function chooseDoctor(id: number) {
    setDoctorId(id);
    setSlots(null);
    setChosen(null);
    setError(null);
  }

  function chooseDate(value: string) {
    if (!value) {
      return;
    }
    setDate(value);
    setSlots(null);
    setChosen(null);
    setError(null);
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
      // Most likely someone booked this time a moment ago: show the fresh list
      setError(errorMessage(e));
      setChosen(null);
      setSlots(null);
      setReloadKey((key) => key + 1);
    } finally {
      setBusy(false);
    }
  }

  function startOver() {
    setBooked(null);
    setChosen(null);
    setSlots(null);
    setReason("");
    setReloadKey((key) => key + 1);
  }

  if (booked) {
    return (
      <div className="max-w-xl rounded-lg border-2 border-teal-200 bg-teal-50 px-5 py-5">
        <p className="text-xs font-medium uppercase tracking-wide text-teal-700">Booked</p>
        <p className="mt-1 text-lg font-medium">{booked.doctorName}</p>
        <p className="text-slate-700">{formatDateTime(booked.startsAt)}</p>
        <div className="mt-4 flex gap-3">
          <Link
            href="/patient"
            className="rounded-md bg-teal-600 px-4 py-2 font-medium text-white hover:bg-teal-700"
          >
            See my appointments
          </Link>
          <button
            onClick={startOver}
            className="rounded-md border border-slate-300 bg-white px-4 py-2 text-slate-700 hover:bg-slate-50"
          >
            Book another
          </button>
        </div>
      </div>
    );
  }

  const isSunday = new Date(`${date}T00:00:00Z`).getUTCDay() === 0;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">Book an appointment</h1>
        <p className="mt-1 text-sm text-slate-600">
          Choose a doctor, a day and a free time. Prefer to just say what you need?{" "}
          <Link href="/patient/book" className="font-medium text-teal-700 underline">
            Book with the assistant
          </Link>
          .
        </p>
      </div>

      {error && <p className="max-w-xl rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</p>}

      {/* 1. Doctor */}
      <section className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-medium">1. Doctor</h2>
          <select
            value={specialization}
            onChange={(e) => setSpecialization(e.target.value)}
            className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
          >
            <option value="">All specializations</option>
            {specializations.map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </select>
        </div>

        {!doctors ? (
          <p className="text-sm text-slate-500">Loading doctors…</p>
        ) : (
          <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {shownDoctors.map((d) => (
              <button
                key={d.id}
                onClick={() => chooseDoctor(d.id)}
                className={`rounded-lg border px-4 py-3 text-left ${
                  d.id === doctorId
                    ? "border-teal-600 bg-teal-50 ring-1 ring-teal-600"
                    : "border-slate-200 bg-white hover:border-teal-400"
                }`}
              >
                <p className="font-medium">
                  Dr. {d.firstName} {d.lastName}
                </p>
                <p className="text-sm text-slate-600">{d.specialization}</p>
              </button>
            ))}
          </div>
        )}
      </section>

      {/* 2. Day */}
      {doctor && (
        <section className="space-y-3">
          <h2 className="font-medium">2. Day</h2>
          <input
            type="date"
            value={date}
            min={today}
            max={addDays(today, MAX_DAYS_AHEAD)}
            onChange={(e) => chooseDate(e.target.value)}
            className="rounded-md border border-slate-300 bg-white px-3 py-2"
          />
          <p className="text-xs text-slate-500">
            Monday to Saturday, up to {MAX_DAYS_AHEAD} days ahead. The clinic is closed on Sundays.
          </p>
        </section>
      )}

      {/* 3. Time */}
      {doctor && (
        <section className="space-y-3">
          <h2 className="font-medium">3. Time on {formatDay(date)}</h2>
          {!slots ? (
            <p className="text-sm text-slate-500">Loading free times…</p>
          ) : slots.length === 0 ? (
            <p className="text-sm text-slate-600">
              {isSunday
                ? "The clinic is closed on Sundays. Please choose another day."
                : `Dr. ${doctor.lastName} has no free times left on this day. Please choose another day.`}
            </p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {slots.map((slot) => (
                <button
                  key={slot.startsAt}
                  onClick={() => setChosen(slot)}
                  className={`rounded-md border px-3 py-1.5 font-mono text-sm ${
                    chosen?.startsAt === slot.startsAt
                      ? "border-teal-600 bg-teal-600 text-white"
                      : "border-slate-300 bg-white hover:border-teal-500"
                  }`}
                >
                  {formatTime(slot.startsAt)}
                </button>
              ))}
            </div>
          )}
        </section>
      )}

      {/* 4. Confirm */}
      {doctor && chosen && (
        <section className="max-w-xl space-y-3 rounded-lg border border-slate-200 bg-white px-5 py-5">
          <h2 className="font-medium">4. Confirm</h2>
          <p>
            <span className="font-medium">
              Dr. {doctor.firstName} {doctor.lastName}
            </span>
            <span className="text-slate-600"> · {formatDateTime(chosen.startsAt)}</span>
          </p>
          <label className="block text-sm">
            <span className="text-slate-600">Reason for the visit (optional)</span>
            <textarea
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              maxLength={500}
              rows={2}
              className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2"
            />
          </label>
          <button
            onClick={book}
            disabled={busy}
            className="rounded-md bg-teal-600 px-5 py-2 font-medium text-white hover:bg-teal-700 disabled:opacity-50"
          >
            {busy ? "Booking…" : "Book appointment"}
          </button>
        </section>
      )}
    </div>
  );
}