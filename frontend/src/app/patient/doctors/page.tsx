"use client";

import { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { PulseArrow } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { errorMessage } from "@/lib/format";
import type { Department, Doctor, Page } from "@/lib/types";

export default function FindDoctorPage() {
  return (
    <RequireRole role="PATIENT">
      <DoctorFinder />
    </RequireRole>
  );
}

// Does this text appear in any of these words? Case doesn't matter.
function matches(query: string, ...texts: string[]): boolean {
  const q = query.trim().toLowerCase();
  return q === "" || texts.some((text) => text.toLowerCase().includes(q));
}

function DoctorFinder() {
  const [departments, setDepartments] = useState<Department[] | null>(null);
  const [doctors, setDoctors] = useState<Doctor[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState("");
  const [chosen, setChosen] = useState<string | null>(null);

  // Both lists once; all searching then happens in the browser, without more requests
  useEffect(() => {
    Promise.all([api<Department[]>("/departments"), api<Page<Doctor>>("/doctors?size=100")])
      .then(([departmentList, doctorPage]) => {
        setDepartments(departmentList);
        setDoctors(doctorPage.content);
      })
      .catch((e) => setError(errorMessage(e)));
  }, []);

  // A department matches by its name, description or keywords ("skin" -> Dermatology);
  // it also stays visible if one of its doctors matches by name
  const shownDepartments = useMemo(() => {
    if (!departments || !doctors) return [];
    return departments.filter(
      (d) =>
        matches(query, d.name, d.description, ...d.keywords) ||
        doctors.some(
          (doc) => doc.specialization.toLowerCase() === d.name.toLowerCase() && matches(query, doc.firstName, doc.lastName),
        ),
    );
  }, [departments, doctors, query]);

  const department = departments?.find((d) => d.name === chosen) ?? null;
  const departmentDoctors = (doctors ?? []).filter(
    (doc) => chosen !== null && doc.specialization.toLowerCase() === chosen.toLowerCase(),
  );

  return (
    <div className="flex flex-col gap-8">
      <section className="flex flex-col gap-3 pt-2">
        <span className="eyebrow">Find a doctor · {departments?.length ?? "…"} departments</span>
        <h1 className="text-4xl font-light leading-[1.04] tracking-[-0.035em] sm:text-6xl">
          Find the right doctor,
          <br />
          <span className="text-wave">in plain words.</span>
        </h1>
      </section>

      <div className="flex max-w-2xl items-center gap-3 rounded-full border border-line bg-white py-2 pl-6 pr-2">
        <label htmlFor="finder-search" className="sr-only">
          Search departments and doctors
        </label>
        <input
          id="finder-search"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setChosen(null);
          }}
          placeholder="Try “skin”, “child”, “ear” or a doctor’s name"
          className="min-h-11 min-w-0 flex-1 bg-transparent outline-none"
        />
        {query && (
          <button onClick={() => setQuery("")} className="min-h-11 rounded-full px-4 text-sm text-muted hover:text-ink">
            Clear
          </button>
        )}
      </div>

      {error && <p className="rounded-2xl bg-red-50 px-4 py-3 text-red-700">{error}</p>}
      {!departments && !error && <p className="text-muted">Loading…</p>}

      {departments && shownDepartments.length === 0 && (
        <p className="text-muted">
          Nothing matches “{query}”. Try another word, or{" "}
          <Link href="/patient/book" className="text-deep hover:underline">
            describe what you need to the AI assistant
          </Link>
          .
        </p>
      )}

      <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {shownDepartments.map((d, index) => {
          const active = d.name === chosen;
          return (
            <button
              key={d.id}
              onClick={() => setChosen(active ? null : d.name)}
              aria-expanded={active}
              className={`flex flex-col gap-2 rounded-3xl border p-5 text-left transition-colors ${
                active ? "border-ocean bg-white ring-4 ring-sky-100" : "border-line bg-white hover:border-tide"
              }`}
            >
              <div className="flex items-baseline justify-between gap-3">
                <span className="font-mono text-xs text-faint">{String(index + 1).padStart(2, "0")}</span>
                <span className="eyebrow">
                  {d.doctorCount} {d.doctorCount === 1 ? "doctor" : "doctors"}
                </span>
              </div>
              <span className="text-xl tracking-tight">{d.name}</span>
              <span className="text-sm leading-relaxed text-muted">{d.description}</span>
              <span className="mt-1 flex flex-wrap gap-1.5">
                {d.keywords.slice(0, 4).map((k) => (
                  <span key={k} className="rounded-full bg-[#eef7fb] px-2.5 py-0.5 text-xs text-[#2f4d5c]">
                    {k}
                  </span>
                ))}
              </span>
            </button>
          );
        })}
      </section>

      {department && (
        <section className="flex flex-col gap-4 rounded-3xl bg-ocean bg-[radial-gradient(circle_at_85%_15%,#0e7490_0,transparent_55%)] p-6 text-white sm:p-8">
          <div className="flex flex-col gap-1">
            <span className="eyebrow text-sky-200">{department.name}</span>
            <span className="text-2xl font-light tracking-tight">
              {departmentDoctors.length === 0 ? "No doctors here yet" : "Choose a doctor"}
            </span>
          </div>
          <div className="grid gap-3 md:grid-cols-2">
            {departmentDoctors.map((doc) => (
              <div key={doc.id} className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-white/10 px-5 py-4">
                <div className="flex flex-col">
                  <span className="text-lg font-light">
                    Dr. {doc.firstName} {doc.lastName}
                  </span>
                  <span className="text-sm text-sky-100">{doc.specialization}</span>
                </div>
                <Link
                  href={`/patient/new?doctor=${doc.id}`}
                  className="inline-flex min-h-11 items-center gap-2 rounded-full bg-white px-5 text-sm font-medium text-ocean hover:bg-sky-50"
                >
                  Book a time
                  <PulseArrow className="h-3 w-5" />
                </Link>
              </div>
            ))}
          </div>
          <p className="text-sm text-sky-100">
            Not sure this is the right department?{" "}
            <Link href="/patient/book" className="text-white underline">
              Ask the AI assistant
            </Link>{" "}
            and describe what you need.
          </p>
        </section>
      )}
    </div>
  );
}
