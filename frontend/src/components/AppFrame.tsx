"use client";

import type { ReactNode } from "react";
import { usePathname } from "next/navigation";
import { Header } from "./Header";

// These pages are full-screen welcome designs with no header
const FULL_SCREEN = ["/login", "/register"];

// Decides what goes around each page: the header and a centred column, or nothing
export function AppFrame({ children }: { children: ReactNode }) {
  const pathname = usePathname();

  if (FULL_SCREEN.includes(pathname)) {
    return <>{children}</>;
  }
  return (
    <>
      <Header />
      <main className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6">{children}</main>
    </>
  );
}