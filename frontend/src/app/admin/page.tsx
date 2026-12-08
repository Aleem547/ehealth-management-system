"use client";

import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from "react";
import { PulseArrow } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api, ApiError } from "@/lib/api";
import { errorMessage, formatDateTime } from "@/lib/format";
import type { Department, Doctor, Page, Patient } from "@/lib/types";

// What GET /api/audit returns for each entry
interface AuditEntry {
  id: number;
  occurredAt: string;
  accountId: number;
  role: string;
  action: string;
  patientId: number | null;
  outcome: "ALLOWED" | "DENIED";
}

type Tab = "doctors" | "patients" | "audit";

const TABS: { id: Tab; label: string }[] = [
  { id: "doctors", label: "Doctors" },
  { id: "patients", label: "Patients" },
  { id: "audit", label: "Audit log" },
];

const inputClass =
  "mt-1.5 min-h-11 w-full rounded-2xl border border-line bg-white px-4 text-sm outline-none focus:border-tide focus:ring-4 focus:ring-sky-100";

export default function AdminHome() {
  const [tab, setTab] = useState<Tab>("doctors");

  return (
    <RequireRole role="ADMIN">
      <div className="flex flex-col gap-8">
        <header className="flex flex-wrap items-end justify-between gap-5">
          <div className="flex flex-col gap-2.5">
            <span className="eyebrow">Administration</span>
            <h1 className="text-4xl font-light leading-[1.04] tracking-[-0.035em] sm:text-5xl">
              Doctors, patients
              <br />
              <span className="text-wave">and every look at a record.</span>
            </h1>
          </div>
          <div role="tablist" className="flex gap-1 rounded-full border border-line bg-white p-1">
            {TABS.map((t) => (
              <button
                key={t.id}
                role="tab"
                aria-selected={tab === t.id}
                onClick={() => setTab(t.id)}
                className={`min-h-10 rounded-full px-5 text-sm transition-colors ${
                  tab === t.id ? "bg-ocean font-medium text-white" : "hover:bg-canvas"
                }`}
              >
                {t.label}
              </button>
            ))}
          </div>
        </header>
        {tab === "doctors" && <Doctors />}
        {tab === "patients" && <Patients />}
        {tab === "audit" && <AuditLog />}
      </div>
    </RequireRole>
  );
}

// A white rounded card holding a table; wide tables scroll sideways on a phone
function TableCard({ head, children }: { head: string[]; children: ReactNode }) {
  return (
    <div className="overflow-x-auto rounded-3xl border border-line bg-white">
      <table className="w-full min-w-[560px] text-sm">
        <thead>
          <tr className="text-left">
            {head.map((h) => (
              <th key={h} className="px-5 pb-3 pt-5 font-mono text-[11px] font-medium uppercase tracking-[0.12em] text-muted">
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  );
}

const cell = "border-t border-line-soft px-5 py-3.5";

function ErrorNote({ message }: { message: string }) {
  return <p className="rounded-2xl bg-red-50 px-4 py-3 text-red-700">{message}</p>;
}

function Doctors() {
  const [doctors, setDoctors] = useState<Doctor[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const page = await api<Page<Doctor>>("/doctors?size=100");
      setDoctors(page.content);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <div className="flex flex-wrap items-start gap-5">
      <section className="flex min-w-0 flex-[999_1_480px] flex-col gap-3">
        {error && <ErrorNote message={error} />}
        {!doctors && !error && <p className="text-muted">Loading…</p>}
        {doctors && (
          <TableCard head={["Name", "Specialization", "Email"]}>
            {doctors.map((d) => (
              <tr key={d.id}>
                <td className={cell}>
                  Dr. {d.firstName} {d.lastName}
                </td>
                <td className={cell}>
                  <span className="rounded-full bg-[#e6f6f3] px-2.5 py-1 text-xs text-lagoon">{d.specialization}</span>
                </td>
                <td className={`${cell} text-muted`}>{d.email}</td>
              </tr>
            ))}
          </TableCard>
        )}
      </section>
      <AddDoctorForm onAdded={load} />
    </div>
  );
}

function AddDoctorForm({ onAdded }: { onAdded: () => void }) {
  const empty = { firstName: "", lastName: "", specialization: "", email: "", phone: "", password: "" };
  const [form, setForm] = useState(empty);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [done, setDone] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  // The departments, so a doctor is always added to one the doctor finder knows
  const [departments, setDepartments] = useState<Department[]>([]);

  useEffect(() => {
    api<Department[]>("/departments")
      .then(setDepartments)
      .catch((e) => setError(errorMessage(e)));
  }, []);

  function update(field: keyof typeof empty, value: string) {
    setForm((previous) => ({ ...previous, [field]: value }));
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setDone(null);
    setBusy(true);
    try {
      await api<Doctor>("/doctors", { method: "POST", body: { ...form, phone: form.phone || null } });
      setDone(`Dr. ${form.firstName} ${form.lastName} can now log in.`);
      setForm(empty);
      onAdded();
    } catch (e) {
      setError(errorMessage(e));
      if (e instanceof ApiError) {
        setFieldErrors(e.fieldErrors);
      }
    } finally {
      setBusy(false);
    }
  }

  // autoComplete stops the browser from filling in the admin's own login here
  const fields: { key: keyof typeof empty; label: string; type?: string; required?: boolean; autoComplete: string }[] = [
    { key: "firstName", label: "First name", required: true, autoComplete: "off" },
    { key: "lastName", label: "Last name", required: true, autoComplete: "off" },
    { key: "specialization", label: "Department", required: true, autoComplete: "off" },
    { key: "email", label: "Email", type: "email", required: true, autoComplete: "off" },
    { key: "phone", label: "Phone · optional", autoComplete: "off" },
    { key: "password", label: "First password · 8+ characters", type: "password", required: true, autoComplete: "new-password" },
  ];

  return (
    <form
      onSubmit={handleSubmit}
      autoComplete="off"
      className="flex flex-[1_1_300px] flex-col gap-3 rounded-3xl border border-line bg-white p-6"
    >
      <span className="eyebrow">New doctor</span>
      <h2 className="text-2xl font-light tracking-tight">Add a doctor</h2>
      {fields.map((field) => (
        <label key={field.key} className="block">
          <span className="eyebrow">{field.label}</span>
          {field.key === "specialization" ? (
            <select
              required
              value={form.specialization}
              onChange={(e) => update("specialization", e.target.value)}
              className={inputClass}
            >
              <option value="">Choose a department</option>
              {departments.map((d) => (
                <option key={d.id} value={d.name}>
                  {d.name}
                </option>
              ))}
            </select>
          ) : (
            <input
              type={field.type ?? "text"}
              required={field.required}
              autoComplete={field.autoComplete}
              value={form[field.key]}
              onChange={(e) => update(field.key, e.target.value)}
              className={inputClass}
            />
          )}
          {fieldErrors[field.key] && <span className="mt-1 block text-xs text-red-700">{fieldErrors[field.key]}</span>}
        </label>
      ))}
      {error && <p className="rounded-2xl bg-red-50 px-4 py-2.5 text-sm text-red-700">{error}</p>}
      {done && <p className="rounded-2xl bg-[#e6f6f3] px-4 py-2.5 text-sm text-[#115e59]">{done}</p>}
      <button
        type="submit"
        disabled={busy}
        className="mt-1 inline-flex min-h-12 items-center justify-center gap-2.5 rounded-full bg-ocean font-medium text-white hover:bg-ink disabled:opacity-50"
      >
        {busy ? "Adding…" : "Add doctor"}
        {!busy && <PulseArrow className="h-3 w-5" />}
      </button>
    </form>
  );
}

function Patients() {
  const [patients, setPatients] = useState<Patient[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<Page<Patient>>("/patients?size=100")
      .then((page) => setPatients(page.content))
      .catch((e) => setError(errorMessage(e)));
  }, []);

  if (error) {
    return <ErrorNote message={error} />;
  }
  if (!patients) {
    return <p className="text-muted">Loading…</p>;
  }
  return (
    <TableCard head={["Id", "Name", "Age", "Blood group", "Phone"]}>
      {patients.map((p) => (
        <tr key={p.id}>
          <td className={`${cell} font-mono text-xs text-muted`}>{p.id}</td>
          <td className={cell}>
            {p.firstName} {p.lastName}
          </td>
          <td className={cell}>{p.age}</td>
          <td className={cell}>{p.bloodGroup ?? "—"}</td>
          <td className={`${cell} text-muted`}>{p.phone}</td>
        </tr>
      ))}
    </TableCard>
  );
}

function AuditLog() {
  const [patientFilter, setPatientFilter] = useState("");
  const [entries, setEntries] = useState<AuditEntry[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async (patientId: string) => {
    const query = patientId ? `&patientId=${encodeURIComponent(patientId)}` : "";
    try {
      const page = await api<Page<AuditEntry>>(`/audit?size=100${query}`);
      setEntries(page.content);
      setError(null);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, []);

  useEffect(() => {
    load("");
  }, [load]);

  function handleFilter(event: FormEvent) {
    event.preventDefault();
    load(patientFilter.trim());
  }

  const denied = entries?.filter((e) => e.outcome === "DENIED").length ?? 0;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-xl text-sm leading-relaxed text-muted">
          Every look at a patient&apos;s records, including blocked attempts. Entries can never be changed or
          deleted.
          {entries && denied > 0 && <span className="text-red-700"> {denied} blocked in this list.</span>}
        </p>
        <form onSubmit={handleFilter} className="flex gap-2 rounded-full border border-line bg-white p-1 pl-4">
          <label htmlFor="audit-patient" className="sr-only">
            Patient id
          </label>
          <input
            id="audit-patient"
            value={patientFilter}
            onChange={(e) => setPatientFilter(e.target.value)}
            inputMode="numeric"
            placeholder="Patient id, e.g. 3"
            className="min-h-10 w-40 bg-transparent text-sm outline-none"
          />
          <button type="submit" className="min-h-10 rounded-full bg-ocean px-5 text-sm font-medium text-white hover:bg-ink">
            Filter
          </button>
        </form>
      </div>

      {error && <ErrorNote message={error} />}
      {!entries && !error && <p className="text-muted">Loading…</p>}
      {entries && (
        <TableCard head={["When", "Who", "Action", "Patient", "Outcome"]}>
          {entries.map((entry) => (
            <tr key={entry.id}>
              <td className={`${cell} whitespace-nowrap`}>{formatDateTime(entry.occurredAt)}</td>
              <td className={cell}>
                {entry.role.charAt(0) + entry.role.slice(1).toLowerCase()}
                <span className="text-muted"> · account {entry.accountId}</span>
              </td>
              <td className={`${cell} font-mono text-xs`}>{entry.action}</td>
              <td className={`${cell} font-mono text-xs`}>{entry.patientId ?? "—"}</td>
              <td className={cell}>
                <span
                  className={`font-mono text-[11px] uppercase tracking-[0.12em] ${
                    entry.outcome === "ALLOWED" ? "text-[#2f8a5e]" : "text-red-700"
                  }`}
                >
                  {entry.outcome.toLowerCase()}
                </span>
              </td>
            </tr>
          ))}
        </TableCard>
      )}
    </div>
  );
}
