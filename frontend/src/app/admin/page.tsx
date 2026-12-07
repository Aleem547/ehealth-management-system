"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import { RequireRole } from "@/components/RequireRole";
import { api, ApiError } from "@/lib/api";
import { errorMessage, formatDateTime } from "@/lib/format";
import type { Doctor, Page, Patient } from "@/lib/types";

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

export default function AdminHome() {
  const [tab, setTab] = useState<Tab>("doctors");

  return (
    <RequireRole role="ADMIN">
      <h1 className="mb-6 text-2xl font-semibold">Administration</h1>
      <nav className="mb-8 flex gap-2 border-b border-slate-200">
        {TABS.map((t) => (
          <button
            key={t.id}
            onClick={() => setTab(t.id)}
            className={`-mb-px border-b-2 px-3 py-2 text-sm ${
              tab === t.id
                ? "border-teal-600 font-medium text-teal-700"
                : "border-transparent text-slate-600 hover:text-slate-900"
            }`}
          >
            {t.label}
          </button>
        ))}
      </nav>
      {tab === "doctors" && <Doctors />}
      {tab === "patients" && <Patients />}
      {tab === "audit" && <AuditLog />}
    </RequireRole>
  );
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
    <div className="grid gap-8 md:grid-cols-[2fr_1fr]">
      <section>
        {error && <p className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</p>}
        {!doctors && !error && <p className="text-slate-500">Loading…</p>}
        {doctors && (
          <table className="w-full overflow-hidden rounded-lg border border-slate-200 bg-white text-sm">
            <thead className="bg-slate-50 text-left text-slate-600">
              <tr>
                <th className="px-4 py-2">Name</th>
                <th className="px-4 py-2">Specialization</th>
                <th className="px-4 py-2">Email</th>
              </tr>
            </thead>
            <tbody>
              {doctors.map((d) => (
                <tr key={d.id} className="border-t border-slate-100">
                  <td className="px-4 py-2">Dr. {d.firstName} {d.lastName}</td>
                  <td className="px-4 py-2">{d.specialization}</td>
                  <td className="px-4 py-2 text-slate-600">{d.email}</td>
                </tr>
              ))}
            </tbody>
          </table>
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

  function update(field: keyof typeof empty, value: string) {
    setForm((previous) => ({ ...previous, [field]: value }));
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setDone(null);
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
    }
  }

  const input = "mt-1 w-full rounded-md border border-slate-300 px-3 py-1.5 text-sm";
  const fields: { key: keyof typeof empty; label: string; type?: string; required?: boolean }[] = [
    { key: "firstName", label: "First name", required: true },
    { key: "lastName", label: "Last name", required: true },
    { key: "specialization", label: "Specialization", required: true },
    { key: "email", label: "Email", type: "email", required: true },
    { key: "phone", label: "Phone (optional)" },
    { key: "password", label: "First password (8+ characters)", type: "password", required: true },
  ];

  return (
    <form onSubmit={handleSubmit} className="space-y-3 rounded-lg border border-slate-200 bg-white p-5">
      <h2 className="font-semibold">Add a doctor</h2>
      {fields.map((field) => (
        <label key={field.key} className="block">
          <span className="text-xs text-slate-600">{field.label}</span>
          <input
            type={field.type ?? "text"}
            required={field.required}
            value={form[field.key]}
            onChange={(e) => update(field.key, e.target.value)}
            className={input}
          />
          {fieldErrors[field.key] && <span className="text-xs text-red-600">{fieldErrors[field.key]}</span>}
        </label>
      ))}
      {error && <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
      {done && <p className="rounded-md bg-teal-50 px-3 py-2 text-sm text-teal-800">{done}</p>}
      <button type="submit" className="w-full rounded-md bg-teal-600 py-2 text-sm font-medium text-white hover:bg-teal-700">
        Add doctor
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
    return <p className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</p>;
  }
  if (!patients) {
    return <p className="text-slate-500">Loading…</p>;
  }
  return (
    <table className="w-full overflow-hidden rounded-lg border border-slate-200 bg-white text-sm">
      <thead className="bg-slate-50 text-left text-slate-600">
        <tr>
          <th className="px-4 py-2">Id</th>
          <th className="px-4 py-2">Name</th>
          <th className="px-4 py-2">Age</th>
          <th className="px-4 py-2">Blood group</th>
          <th className="px-4 py-2">Phone</th>
        </tr>
      </thead>
      <tbody>
        {patients.map((p) => (
          <tr key={p.id} className="border-t border-slate-100">
            <td className="px-4 py-2 text-slate-500">{p.id}</td>
            <td className="px-4 py-2">{p.firstName} {p.lastName}</td>
            <td className="px-4 py-2">{p.age}</td>
            <td className="px-4 py-2">{p.bloodGroup ?? "-"}</td>
            <td className="px-4 py-2">{p.phone}</td>
          </tr>
        ))}
      </tbody>
    </table>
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

  return (
    <div className="space-y-4">
      <p className="text-sm text-slate-600">
        Every look at a patient&apos;s records, including blocked attempts. Entries can never be changed or deleted.
      </p>
      <form onSubmit={handleFilter} className="flex gap-2">
        <input
          value={patientFilter}
          onChange={(e) => setPatientFilter(e.target.value)}
          inputMode="numeric"
          placeholder="Patient id, e.g. 2"
          className="w-48 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
        />
        <button type="submit" className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm hover:bg-slate-50">
          Filter
        </button>
      </form>

      {error && <p className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</p>}
      {entries && (
        <table className="w-full overflow-hidden rounded-lg border border-slate-200 bg-white text-sm">
          <thead className="bg-slate-50 text-left text-slate-600">
            <tr>
              <th className="px-4 py-2">When</th>
              <th className="px-4 py-2">Who</th>
              <th className="px-4 py-2">Action</th>
              <th className="px-4 py-2">Patient</th>
              <th className="px-4 py-2">Outcome</th>
            </tr>
          </thead>
          <tbody>
            {entries.map((entry) => (
              <tr key={entry.id} className="border-t border-slate-100">
                <td className="px-4 py-2 whitespace-nowrap">{formatDateTime(entry.occurredAt)}</td>
                <td className="px-4 py-2">{entry.role.toLowerCase()} (account {entry.accountId})</td>
                <td className="px-4 py-2 font-mono text-xs">{entry.action}</td>
                <td className="px-4 py-2">{entry.patientId ?? "-"}</td>
                <td className="px-4 py-2">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                      entry.outcome === "ALLOWED" ? "bg-teal-50 text-teal-700" : "bg-red-50 text-red-700"
                    }`}
                  >
                    {entry.outcome.toLowerCase()}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}