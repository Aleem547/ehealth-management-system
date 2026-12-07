"use client";

import { useCallback, useEffect, useState } from "react";
import { PatientNav } from "@/components/PatientNav";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { errorMessage, formatDateTime } from "@/lib/format";
import type { Appointment, Page } from "@/lib/types";

export default function PatientHome() {
  return (
    <RequireRole role="PATIENT">
      <PatientNav />
      <MyAppointments />
    </RequireRole>
  );
}

function MyAppointments() {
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

  if (error) {
    return <p className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</p>;
  }
  if (!appointments) {
    return <p className="text-slate-500">Loading…</p>;
  }

  const now = Date.now();
  const upcoming = appointments
    .filter((a) => a.status === "SCHEDULED" && new Date(a.startsAt).getTime() > now)
    .sort((a, b) => a.startsAt.localeCompare(b.startsAt));
  const past = appointments.filter((a) => !upcoming.includes(a));

  return (
    <div className="space-y-10">
      <section>
        <h1 className="mb-4 text-2xl font-semibold">Upcoming</h1>
        {upcoming.length === 0 ? (
          <p className="text-slate-500">No upcoming appointments.</p>
        ) : (
          <ul className="space-y-3">
            {upcoming.map((a) => (
              <AppointmentCard key={a.id} appointment={a} onCancel={() => cancel(a)} />
            ))}
          </ul>
        )}
      </section>

      {past.length > 0 && (
        <section>
          <h2 className="mb-4 text-lg font-semibold text-slate-700">Past and cancelled</h2>
          <ul className="space-y-3">
            {past.map((a) => (
              <AppointmentCard key={a.id} appointment={a} />
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

const STATUS_STYLE: Record<Appointment["status"], string> = {
  SCHEDULED: "bg-teal-50 text-teal-700",
  COMPLETED: "bg-slate-100 text-slate-600",
  CANCELLED: "bg-red-50 text-red-700",
};

function AppointmentCard({ appointment, onCancel }: { appointment: Appointment; onCancel?: () => void }) {
  return (
    <li className="flex items-center justify-between rounded-lg border border-slate-200 bg-white px-5 py-4">
      <div>
        <p className="font-medium">{appointment.doctorName}</p>
        <p className="text-sm text-slate-600">{formatDateTime(appointment.startsAt)}</p>
        {appointment.reason && <p className="mt-1 text-sm text-slate-500">{appointment.reason}</p>}
      </div>
      <div className="flex items-center gap-3">
        <span className={`rounded-full px-3 py-1 text-xs font-medium ${STATUS_STYLE[appointment.status]}`}>
          {appointment.status.toLowerCase()}
        </span>
        {onCancel && (
          <button onClick={onCancel} className="text-sm text-red-600 hover:text-red-800">
            Cancel
          </button>
        )}
      </div>
    </li>
  );
}