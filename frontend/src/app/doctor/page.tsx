"use client";

import { useCallback, useEffect, useState } from "react";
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
import type { Appointment, Patient } from "@/lib/types";

export default function DoctorHome() {
  return (
    <RequireRole role="DOCTOR">
      <WeekSchedule />
    </RequireRole>
  );
}

function WeekSchedule() {
  const { session } = useAuth();
  const [weekStart, setWeekStart] = useState(() => mondayOf(hospitalToday()));
  const [appointments, setAppointments] = useState<Appointment[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    const from = encodeURIComponent(startOfHospitalDay(weekStart));
    const to = encodeURIComponent(startOfHospitalDay(addDays(weekStart, 7)));
    try {
      const list = await api<Appointment[]>(
        `/doctors/${session?.doctorId}/appointments?from=${from}&to=${to}`,
      );
      setAppointments(list);
      setError(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [session, weekStart]);

  useEffect(() => {
    load();
  }, [load]);

  async function complete(appointment: Appointment) {
    try {
      await api(`/appointments/${appointment.id}/complete`, { method: "POST" });
      await load();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  // Monday to Saturday: the clinic is closed on Sunday
  const days = Array.from({ length: 6 }, (_, index) => addDays(weekStart, index));

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-semibold">My schedule</h1>
        <div className="flex items-center gap-2 text-sm">
          <button onClick={() => setWeekStart(addDays(weekStart, -7))} className="rounded-md border border-slate-300 bg-white px-3 py-1 hover:bg-slate-50">
            ← Previous
          </button>
          <button onClick={() => setWeekStart(mondayOf(hospitalToday()))} className="rounded-md border border-slate-300 bg-white px-3 py-1 hover:bg-slate-50">
            This week
          </button>
          <button onClick={() => setWeekStart(addDays(weekStart, 7))} className="rounded-md border border-slate-300 bg-white px-3 py-1 hover:bg-slate-50">
            Next →
          </button>
        </div>
      </div>

      {error && <p className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</p>}
      {!appointments && !error && <p className="text-slate-500">Loading…</p>}

      {appointments &&
        days.map((day) => {
          const forDay = appointments.filter((a) => hospitalDateOf(a.startsAt) === day);
          return (
            <section key={day}>
              <h2 className="mb-2 text-sm font-semibold text-slate-700">{formatDay(day)}</h2>
              {forDay.length === 0 ? (
                <p className="text-sm text-slate-400">No appointments</p>
              ) : (
                <ul className="space-y-2">
                  {forDay.map((a) => (
                    <ScheduleRow key={a.id} appointment={a} onComplete={() => complete(a)} />
                  ))}
                </ul>
              )}
            </section>
          );
        })}
    </div>
  );
}

const STATUS_STYLE: Record<Appointment["status"], string> = {
  SCHEDULED: "bg-teal-50 text-teal-700",
  COMPLETED: "bg-slate-100 text-slate-600",
  CANCELLED: "bg-red-50 text-red-700 line-through",
};

function ScheduleRow({ appointment, onComplete }: { appointment: Appointment; onComplete: () => void }) {
  const [patient, setPatient] = useState<Patient | null>(null);
  const [open, setOpen] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Opening a patient's details is a look at their records, so the backend
  // writes it to the audit log. We only fetch when the doctor actually asks.
  async function toggleDetails() {
    if (!open && !patient) {
      try {
        setPatient(await api<Patient>(`/patients/${appointment.patientId}`));
      } catch (e) {
        setError(errorMessage(e));
      }
    }
    setOpen(!open);
  }

  return (
    <li className="rounded-lg border border-slate-200 bg-white px-4 py-3">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <span className="w-14 font-mono text-sm text-slate-600">{formatTime(appointment.startsAt)}</span>
          <button onClick={toggleDetails} className="font-medium text-slate-900 hover:text-teal-700">
            {appointment.patientName}
          </button>
          {appointment.reason && <span className="text-sm text-slate-500">{appointment.reason}</span>}
        </div>
        <div className="flex items-center gap-3">
          <span className={`rounded-full px-3 py-1 text-xs font-medium ${STATUS_STYLE[appointment.status]}`}>
            {appointment.status.toLowerCase()}
          </span>
          {appointment.status === "SCHEDULED" && (
            <button onClick={onComplete} className="text-sm text-teal-700 hover:text-teal-900">
              Mark completed
            </button>
          )}
        </div>
      </div>

      {error && <p className="mt-2 text-sm text-red-700">{error}</p>}
      {open && patient && (
        <dl className="mt-3 grid grid-cols-4 gap-2 border-t border-slate-100 pt-3 text-sm">
          <div>
            <dt className="text-slate-500">Age</dt>
            <dd>{patient.age}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Gender</dt>
            <dd>{patient.gender.toLowerCase()}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Blood group</dt>
            <dd>{patient.bloodGroup ?? "not known"}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Phone</dt>
            <dd>{patient.phone}</dd>
          </div>
        </dl>
      )}
    </li>
  );
}