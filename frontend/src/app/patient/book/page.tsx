"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";

// This page became part of AI booking. Old links and bookmarks still work: they land there,
// with anything in the address (e.g. a reminder's ?reschedule=12&message=...) kept.
export default function MovedToCare() {
  const router = useRouter();
  useEffect(() => {
    router.replace(`/patient/care${window.location.search}`);
  }, [router]);
  return <p className="text-muted">Opening AI booking…</p>;
}
