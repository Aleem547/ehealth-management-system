"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

const LINKS = [
  { href: "/patient", label: "My appointments" },
  { href: "/patient/new", label: "Book an appointment" },
  { href: "/patient/book", label: "Book with the assistant" },
  { href: "/patient/assistant", label: "Ask a question" },
];

export function PatientNav() {
  const pathname = usePathname();

  return (
    <nav className="mb-8 flex gap-2 border-b border-slate-200">
      {LINKS.map((link) => {
        const active = pathname === link.href;
        return (
          <Link
            key={link.href}
            href={link.href}
            className={`-mb-px border-b-2 px-3 py-2 text-sm ${
              active
                ? "border-teal-600 font-medium text-teal-700"
                : "border-transparent text-slate-600 hover:text-slate-900"
            }`}
          >
            {link.label}
          </Link>
        );
      })}
    </nav>
  );
}