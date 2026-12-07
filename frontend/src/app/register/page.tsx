"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ApiError } from "@/lib/api";
import { useAuth, type RegisterForm } from "@/lib/auth";

const BLOOD_GROUPS = ["A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"];

export default function RegisterPage() {
  const { register } = useAuth();
  const router = useRouter();
  const [form, setForm] = useState({
    firstName: "",
    lastName: "",
    dateOfBirth: "",
    gender: "FEMALE" as RegisterForm["patient"]["gender"],
    bloodGroup: "",
    email: "",
    phone: "",
    password: "",
  });
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  function update(field: keyof typeof form, value: string) {
    setForm((previous) => ({ ...previous, [field]: value }));
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setBusy(true);
    try {
      const { password, bloodGroup, ...patient } = form;
      await register({
        patient: { ...patient, bloodGroup: bloodGroup || undefined },
        password,
      });
      router.replace("/patient");
    } catch (e) {
      if (e instanceof ApiError) {
        setError(e.message);
        setFieldErrors(e.fieldErrors);
      } else {
        setError("Something went wrong. Please try again.");
      }
    } finally {
      setBusy(false);
    }
  }

  // The backend names fields like "patient.email" or "password"
  function fieldError(field: string) {
    const message = fieldErrors[`patient.${field}`] ?? fieldErrors[field];
    return message && <span className="mt-1 block text-xs text-red-600">{message}</span>;
  }

  const input = "mt-1 w-full rounded-md border border-slate-300 px-3 py-2";

  return (
    <div className="mx-auto max-w-lg rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
      <h1 className="mb-6 text-xl font-semibold">Create a patient account</h1>
      <form onSubmit={handleSubmit} className="grid grid-cols-2 gap-4">
        <label className="block">
          <span className="text-sm text-slate-600">First name</span>
          <input required value={form.firstName} onChange={(e) => update("firstName", e.target.value)} className={input} />
          {fieldError("firstName")}
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Last name</span>
          <input required value={form.lastName} onChange={(e) => update("lastName", e.target.value)} className={input} />
          {fieldError("lastName")}
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Date of birth</span>
          <input type="date" required value={form.dateOfBirth} onChange={(e) => update("dateOfBirth", e.target.value)} className={input} />
          {fieldError("dateOfBirth")}
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Gender</span>
          <select value={form.gender} onChange={(e) => update("gender", e.target.value)} className={input}>
            <option value="FEMALE">Female</option>
            <option value="MALE">Male</option>
            <option value="OTHER">Other</option>
          </select>
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Blood group (optional)</span>
          <select value={form.bloodGroup} onChange={(e) => update("bloodGroup", e.target.value)} className={input}>
            <option value="">Not known</option>
            {BLOOD_GROUPS.map((group) => (
              <option key={group} value={group}>{group}</option>
            ))}
          </select>
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Phone</span>
          <input required value={form.phone} onChange={(e) => update("phone", e.target.value)} className={input} />
          {fieldError("phone")}
        </label>
        <label className="col-span-2 block">
          <span className="text-sm text-slate-600">Email</span>
          <input type="email" required value={form.email} onChange={(e) => update("email", e.target.value)} className={input} />
          {fieldError("email")}
        </label>
        <label className="col-span-2 block">
          <span className="text-sm text-slate-600">Password (at least 8 characters)</span>
          <input type="password" required minLength={8} maxLength={72} value={form.password} onChange={(e) => update("password", e.target.value)} className={input} />
          {fieldError("password")}
        </label>

        {error && <p className="col-span-2 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}

        <button
          type="submit"
          disabled={busy}
          className="col-span-2 rounded-md bg-teal-600 py-2 font-medium text-white hover:bg-teal-700 disabled:opacity-50"
        >
          {busy ? "Creating account…" : "Create account"}
        </button>
      </form>
      <p className="mt-6 text-center text-sm text-slate-600">
        Already registered? <Link href="/login" className="text-teal-700 hover:underline">Log in</Link>
      </p>
    </div>
  );
}