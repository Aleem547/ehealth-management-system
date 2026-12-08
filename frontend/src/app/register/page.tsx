"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { PulseArrow } from "@/components/Pulse";
import { WelcomeShell, inputClass, submitClass } from "@/components/WelcomeShell";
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
    return message && <span className="mt-1 block text-xs text-red-700">{message}</span>;
  }

  return (
    <WelcomeShell step="New patient" title="Create your account" corner={{ href: "/login", label: "Log in" }}>
      <form onSubmit={handleSubmit} className="grid grid-cols-2 gap-4">
        <label className="block">
          <span className="eyebrow">First name</span>
          <input required autoComplete="given-name" value={form.firstName} onChange={(e) => update("firstName", e.target.value)} className={inputClass} />
          {fieldError("firstName")}
        </label>
        <label className="block">
          <span className="eyebrow">Last name</span>
          <input required autoComplete="family-name" value={form.lastName} onChange={(e) => update("lastName", e.target.value)} className={inputClass} />
          {fieldError("lastName")}
        </label>
        <label className="block">
          <span className="eyebrow">Date of birth</span>
          <input type="date" required autoComplete="bday" value={form.dateOfBirth} onChange={(e) => update("dateOfBirth", e.target.value)} className={inputClass} />
          {fieldError("dateOfBirth")}
        </label>
        <label className="block">
          <span className="eyebrow">Gender</span>
          <select value={form.gender} onChange={(e) => update("gender", e.target.value)} className={inputClass}>
            <option value="FEMALE">Female</option>
            <option value="MALE">Male</option>
            <option value="OTHER">Other</option>
          </select>
        </label>
        <label className="block">
          <span className="eyebrow">Blood group</span>
          <select value={form.bloodGroup} onChange={(e) => update("bloodGroup", e.target.value)} className={inputClass}>
            <option value="">Not known</option>
            {BLOOD_GROUPS.map((group) => (
              <option key={group} value={group}>
                {group}
              </option>
            ))}
          </select>
        </label>
        <label className="block">
          <span className="eyebrow">Phone</span>
          <input required autoComplete="tel" value={form.phone} onChange={(e) => update("phone", e.target.value)} className={inputClass} />
          {fieldError("phone")}
        </label>
        <label className="col-span-2 block">
          <span className="eyebrow">Email</span>
          <input type="email" required autoComplete="email" value={form.email} onChange={(e) => update("email", e.target.value)} className={inputClass} />
          {fieldError("email")}
        </label>
        <label className="col-span-2 block">
          <span className="eyebrow">Password · at least 8 characters</span>
          <input type="password" required minLength={8} maxLength={72} autoComplete="new-password" value={form.password} onChange={(e) => update("password", e.target.value)} className={inputClass} />
          {fieldError("password")}
        </label>

        {error && <p className="col-span-2 rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}

        <button type="submit" disabled={busy} className={`col-span-2 mt-1 ${submitClass}`}>
          {busy ? "Creating account…" : "Create account"}
          {!busy && <PulseArrow className="h-3 w-5" />}
        </button>
      </form>
      <p className="mt-6 text-center text-sm text-muted">
        Already registered?{" "}
        <Link href="/login" className="font-medium text-deep hover:underline">
          Log in
        </Link>
      </p>
    </WelcomeShell>
  );
}