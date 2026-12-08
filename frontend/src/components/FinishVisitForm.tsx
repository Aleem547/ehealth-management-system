"use client";

import { useState, type FormEvent } from "react";
import { PulseArrow } from "./Pulse";
import { api, ApiError } from "@/lib/api";
import { errorMessage, formatDay, formatTime, hospitalDateOf, hospitalToday } from "@/lib/format";
import type { Appointment, LabLine, PrescriptionLine } from "@/lib/types";

const emptyMedicine = (): PrescriptionLine => ({ medicine: "", dose: "", frequency: "", duration: "", instructions: "" });
const emptyLab = (): LabLine => ({ testName: "", result: "", unit: "", referenceRange: "", takenOn: hospitalToday() });

const box =
  "min-h-11 w-full rounded-2xl border border-line bg-white px-4 text-sm outline-none focus:border-tide focus:ring-4 focus:ring-sky-100";

// The doctor's notes, prescription and lab results for one visit.
// Saving also marks the visit completed. A record can't be changed afterwards.
export function FinishVisitForm({
  appointment,
  onSaved,
  onCancel,
}: {
  appointment: Appointment;
  onSaved: () => void;
  onCancel: () => void;
}) {
  const [diagnosis, setDiagnosis] = useState("");
  const [notes, setNotes] = useState("");
  const [followUp, setFollowUp] = useState("");
  const [medicines, setMedicines] = useState<PrescriptionLine[]>([]);
  const [labs, setLabs] = useState<LabLine[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function editMedicine(index: number, field: keyof PrescriptionLine, value: string) {
    setMedicines((list) => list.map((m, i) => (i === index ? { ...m, [field]: value } : m)));
  }

  function editLab(index: number, field: keyof LabLine, value: string) {
    setLabs((list) => list.map((l, i) => (i === index ? { ...l, [field]: value } : l)));
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (!window.confirm("Save this record and complete the visit? It can't be changed afterwards.")) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await api(`/appointments/${appointment.id}/record`, {
        method: "POST",
        body: { diagnosis, notes, followUp, prescriptions: medicines, labResults: labs },
      });
      onSaved();
    } catch (e) {
      const fields = e instanceof ApiError ? Object.keys(e.fieldErrors) : [];
      setError(fields.length > 0 ? `${errorMessage(e)}: ${fields.join(", ")}` : errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-6 rounded-3xl border border-line bg-white p-6 sm:p-8">
      <div className="flex flex-col gap-1">
        <span className="eyebrow">Finish visit · written once, then locked</span>
        <h2 className="text-3xl font-light tracking-tight">{appointment.patientName}</h2>
        <span className="text-sm text-muted">
          {formatDay(hospitalDateOf(appointment.startsAt))} · {formatTime(appointment.startsAt)}
          {appointment.reason && ` · “${appointment.reason}”`}
        </span>
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <label className="block">
          <span className="eyebrow">Diagnosis · optional</span>
          <input value={diagnosis} onChange={(e) => setDiagnosis(e.target.value)} maxLength={500} className={`mt-1.5 ${box}`} />
        </label>
        <label className="block">
          <span className="eyebrow">Follow-up · optional</span>
          <input
            value={followUp}
            onChange={(e) => setFollowUp(e.target.value)}
            maxLength={500}
            placeholder="e.g. Review in 2 weeks"
            className={`mt-1.5 ${box}`}
          />
        </label>
        <label className="block md:col-span-2">
          <span className="eyebrow">Notes</span>
          <textarea
            required
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            maxLength={4000}
            rows={4}
            className="mt-1.5 w-full rounded-2xl border border-line px-4 py-3 text-sm outline-none focus:border-tide focus:ring-4 focus:ring-sky-100"
          />
        </label>
      </div>

      <section className="flex flex-col gap-3">
        <div className="flex items-center justify-between">
          <h3 className="text-xl font-light">Prescription</h3>
          <button type="button" onClick={() => setMedicines((l) => [...l, emptyMedicine()])} className="min-h-11 rounded-full border border-line px-4 text-sm hover:border-tide">
            + Add medicine
          </button>
        </div>
        {medicines.length === 0 && <p className="text-sm text-faint">No medicines.</p>}
        {medicines.map((m, i) => (
          <div key={i} className="grid gap-2 rounded-2xl bg-[#f2f9fc] p-3 sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1.5fr_1fr_2fr_auto]">
            <input required aria-label="Medicine" placeholder="Medicine" value={m.medicine} onChange={(e) => editMedicine(i, "medicine", e.target.value)} className={box} />
            <input required aria-label="Dose" placeholder="Dose, e.g. 500 mg" value={m.dose} onChange={(e) => editMedicine(i, "dose", e.target.value)} className={box} />
            <input required aria-label="How often" placeholder="How often" value={m.frequency} onChange={(e) => editMedicine(i, "frequency", e.target.value)} className={box} />
            <input required aria-label="For how long" placeholder="How long" value={m.duration} onChange={(e) => editMedicine(i, "duration", e.target.value)} className={box} />
            <input aria-label="Instructions" placeholder="Instructions, e.g. after food" value={m.instructions ?? ""} onChange={(e) => editMedicine(i, "instructions", e.target.value)} className={box} />
            <button type="button" aria-label="Remove medicine" onClick={() => setMedicines((l) => l.filter((_, j) => j !== i))} className="min-h-11 min-w-11 rounded-full text-red-700 hover:bg-red-50">
              ×
            </button>
          </div>
        ))}
      </section>

      <section className="flex flex-col gap-3">
        <div className="flex items-center justify-between">
          <h3 className="text-xl font-light">Lab results</h3>
          <button type="button" onClick={() => setLabs((l) => [...l, emptyLab()])} className="min-h-11 rounded-full border border-line px-4 text-sm hover:border-tide">
            + Add result
          </button>
        </div>
        {labs.length === 0 && <p className="text-sm text-faint">No lab results.</p>}
        {labs.map((l, i) => (
          <div key={i} className="grid gap-2 rounded-2xl bg-[#f2f9fc] p-3 sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1fr_1.5fr_1.5fr_auto]">
            <input required aria-label="Test" placeholder="Test, e.g. Haemoglobin" value={l.testName} onChange={(e) => editLab(i, "testName", e.target.value)} className={box} />
            <input required aria-label="Result" placeholder="Result" value={l.result} onChange={(e) => editLab(i, "result", e.target.value)} className={box} />
            <input aria-label="Unit" placeholder="Unit" value={l.unit ?? ""} onChange={(e) => editLab(i, "unit", e.target.value)} className={box} />
            <input aria-label="Normal range" placeholder="Normal range" value={l.referenceRange ?? ""} onChange={(e) => editLab(i, "referenceRange", e.target.value)} className={box} />
            <input required type="date" aria-label="Date taken" max={hospitalToday()} value={l.takenOn} onChange={(e) => editLab(i, "takenOn", e.target.value)} className={box} />
            <button type="button" aria-label="Remove result" onClick={() => setLabs((list) => list.filter((_, j) => j !== i))} className="min-h-11 min-w-11 rounded-full text-red-700 hover:bg-red-50">
              ×
            </button>
          </div>
        ))}
      </section>

      {error && <p className="rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}

      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line-soft pt-5">
        <button type="button" onClick={onCancel} className="min-h-11 text-sm text-muted hover:text-ink">
          Cancel
        </button>
        <button
          type="submit"
          disabled={busy}
          className="inline-flex min-h-12 items-center gap-2.5 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink disabled:opacity-50"
        >
          {busy ? "Saving…" : "Save record and complete visit"}
          {!busy && <PulseArrow className="h-3 w-5" />}
        </button>
      </div>
    </form>
  );
}
