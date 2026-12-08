"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { errorMessage, formatDay, formatTime, hospitalDateOf } from "@/lib/format";
import type { MedicalRecord } from "@/lib/types";

export default function RecordsPage() {
  return (
    <RequireRole role="PATIENT">
      <MyRecords />
    </RequireRole>
  );
}

type View = "visits" | "prescriptions" | "labs";

const shortDate = new Intl.DateTimeFormat("en-IN", { timeZone: "UTC", day: "numeric", month: "short", year: "numeric" });

function MyRecords() {
  const { session } = useAuth();
  const [records, setRecords] = useState<MedicalRecord[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [view, setView] = useState<View>("visits");

  // One request for everything; every look is written to the audit log by the backend
  useEffect(() => {
    api<MedicalRecord[]>(`/patients/${session?.patientId}/records`)
      .then(setRecords)
      .catch((e) => setError(errorMessage(e)));
  }, [session]);

  const prescriptions = (records ?? []).flatMap((r) =>
    (r.record?.prescriptions ?? []).map((p) => ({ ...p, visit: r })),
  );
  const labs = (records ?? []).flatMap((r) => (r.record?.labResults ?? []).map((l) => ({ ...l, visit: r })));

  const tabs: { id: View; label: string; count: number }[] = [
    { id: "visits", label: "Visits", count: records?.length ?? 0 },
    { id: "prescriptions", label: "Prescriptions", count: prescriptions.length },
    { id: "labs", label: "Lab results", count: labs.length },
  ];

  return (
    <div className="flex flex-col gap-8">
      <header className="flex flex-wrap items-end justify-between gap-5">
        <div className="flex flex-col gap-2.5">
          <span className="eyebrow">My records · only you and your doctors can see these</span>
          <h1 className="text-4xl font-light leading-[1.04] tracking-[-0.035em] sm:text-6xl">
            Your health history,
            <br />
            <span className="text-wave">all in one place.</span>
          </h1>
        </div>
        <div role="tablist" className="flex gap-1 rounded-full border border-line bg-white p-1">
          {tabs.map((t) => (
            <button
              key={t.id}
              role="tab"
              aria-selected={view === t.id}
              onClick={() => setView(t.id)}
              className={`min-h-10 rounded-full px-4 text-sm transition-colors ${
                view === t.id ? "bg-ocean font-medium text-white" : "hover:bg-canvas"
              }`}
            >
              {t.label} <span className={view === t.id ? "text-sky-200" : "text-faint"}>{t.count}</span>
            </button>
          ))}
        </div>
      </header>

      {error && <p className="rounded-2xl bg-red-50 px-4 py-3 text-red-700">{error}</p>}
      {!records && !error && <p className="text-muted">Loading…</p>}

      {records && records.length === 0 && (
        <div className="flex flex-col gap-2 rounded-3xl border border-line bg-white p-7">
          <span className="text-2xl font-light">No completed visits yet</span>
          <span className="text-muted">
            After a visit, your doctor&apos;s notes, prescriptions and results appear here.{" "}
            <Link href="/patient/doctors" className="text-deep hover:underline">
              Find a doctor
            </Link>
          </span>
        </div>
      )}

      {records && records.length > 0 && view === "visits" && (
        <ol className="flex flex-col gap-4 border-l-2 border-line pl-6">
          {records.map((r) => (
            <li key={r.appointmentId} className="relative">
              <span className="absolute -left-[33px] top-7 h-3 w-3 rounded-full border-2 border-canvas bg-tide" aria-hidden="true" />
              <VisitCard record={r} />
            </li>
          ))}
        </ol>
      )}

      {records && records.length > 0 && view === "prescriptions" && (
        <List empty="No prescriptions yet.">
          {prescriptions.map((p, i) => (
            <div key={i} className="flex flex-wrap items-baseline justify-between gap-3 border-t border-line-soft px-6 py-4 first:border-t-0">
              <div className="flex flex-col">
                <span className="text-lg font-light">
                  {p.medicine} <span className="text-muted">· {p.dose}</span>
                </span>
                <span className="text-sm text-muted">
                  {p.frequency} · {p.duration}
                  {p.instructions && ` · ${p.instructions}`}
                </span>
              </div>
              <span className="text-sm text-muted">
                {p.visit.doctorName} · {formatDay(hospitalDateOf(p.visit.startsAt))}
              </span>
            </div>
          ))}
        </List>
      )}

      {records && records.length > 0 && view === "labs" && (
        <List empty="No lab results yet.">
          {labs.map((l, i) => (
            <div key={i} className="grid gap-1 border-t border-line-soft px-6 py-4 first:border-t-0 sm:grid-cols-[2fr_1fr_1fr_1fr] sm:items-baseline">
              <span>{l.testName}</span>
              <span className="text-lg font-light">
                {l.result} {l.unit && <span className="text-sm text-muted">{l.unit}</span>}
              </span>
              <span className="text-sm text-muted">{l.referenceRange ? `Normal ${l.referenceRange}` : ""}</span>
              <span className="text-sm text-muted">{shortDate.format(new Date(`${l.takenOn}T00:00:00Z`))}</span>
            </div>
          ))}
        </List>
      )}

      <p className="text-xs leading-relaxed text-muted">
        These records are written by your doctors and can&apos;t be changed. If something looks wrong, please talk to
        your doctor. The AI assistant does not read or explain medical records.
      </p>
    </div>
  );
}

function List({ empty, children }: { empty: string; children: React.ReactNode[] }) {
  if (children.length === 0) {
    return <p className="text-muted">{empty}</p>;
  }
  return <div className="overflow-hidden rounded-3xl border border-line bg-white">{children}</div>;
}

function VisitCard({ record: r }: { record: MedicalRecord }) {
  const notes = r.record;
  return (
    <article className="flex flex-col gap-4 rounded-3xl border border-line bg-white p-6">
      <div className="flex flex-wrap items-baseline justify-between gap-3">
        <div className="flex flex-col">
          <span className="eyebrow">
            {formatDay(hospitalDateOf(r.startsAt))} · {formatTime(r.startsAt)}
          </span>
          <span className="text-xl tracking-tight">{r.doctorName}</span>
          <span className="text-sm text-muted">{r.specialization}</span>
        </div>
        {notes?.diagnosis && (
          <span className="rounded-full bg-[#e6f6f3] px-3 py-1 text-sm text-[#115e59]">{notes.diagnosis}</span>
        )}
      </div>

      {!notes ? (
        <p className="text-sm text-faint">Completed. The doctor didn&apos;t write notes for this visit.</p>
      ) : (
        <>
          <p className="font-light leading-relaxed">{notes.notes}</p>
          {notes.followUp && (
            <p className="text-sm">
              <span className="eyebrow">Follow-up </span>
              {notes.followUp}
            </p>
          )}

          {notes.prescriptions.length > 0 && (
            <div className="flex flex-col gap-2 rounded-2xl bg-[#f2f9fc] p-4">
              <span className="eyebrow">Prescription</span>
              {notes.prescriptions.map((p, i) => (
                <div key={i} className="flex flex-wrap justify-between gap-2 text-sm">
                  <span>
                    <span className="font-medium">{p.medicine}</span> · {p.dose}
                  </span>
                  <span className="text-muted">
                    {p.frequency} · {p.duration}
                    {p.instructions && ` · ${p.instructions}`}
                  </span>
                </div>
              ))}
            </div>
          )}

          {notes.labResults.length > 0 && (
            <div className="flex flex-col gap-2 rounded-2xl bg-[#f2f9fc] p-4">
              <span className="eyebrow">Lab results</span>
              {notes.labResults.map((l, i) => (
                <div key={i} className="flex flex-wrap justify-between gap-2 text-sm">
                  <span className="font-medium">{l.testName}</span>
                  <span>
                    {l.result} {l.unit}
                    {l.referenceRange && <span className="text-muted"> · normal {l.referenceRange}</span>}
                  </span>
                </div>
              ))}
            </div>
          )}
        </>
      )}
    </article>
  );
}
