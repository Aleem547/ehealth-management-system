"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { formatDay, formatTime, hospitalDateOf } from "@/lib/format";
import type { Reminder } from "@/lib/types";

// Checked once a minute: reminders are made every few minutes, so this is plenty
const REFRESH_MS = 60_000;

export function ReminderBell() {
  const router = useRouter();
  const [reminders, setReminders] = useState<Reminder[]>([]);
  const [open, setOpen] = useState(false);
  const panelRef = useRef<HTMLDivElement>(null);

  const load = useCallback(async () => {
    try {
      setReminders(await api<Reminder[]>("/reminders"));
    } catch {
      // The bell is a convenience: if it can't load, the rest of the page still works
    }
  }, []);

  useEffect(() => {
    load();
    const timer = setInterval(load, REFRESH_MS);
    return () => clearInterval(timer);
  }, [load]);

  // Close when clicking anywhere else
  useEffect(() => {
    if (!open) return;
    function onClick(event: MouseEvent) {
      if (!panelRef.current?.contains(event.target as Node)) setOpen(false);
    }
    document.addEventListener("mousedown", onClick);
    return () => document.removeEventListener("mousedown", onClick);
  }, [open]);

  async function markRead(reminder: Reminder) {
    setReminders((list) => list.map((r) => (r.id === reminder.id ? { ...r, read: true } : r)));
    try {
      await api(`/reminders/${reminder.id}/read`, { method: "POST" });
    } catch {
      load();
    }
  }

  // Hand the visit to the AI booking assistant with the message already written
  async function reschedule(reminder: Reminder) {
    await markRead(reminder);
    setOpen(false);
    const message =
      `Move my appointment with ${reminder.doctorName} on ` +
      `${formatDay(hospitalDateOf(reminder.startsAt))} at ${formatTime(reminder.startsAt)} to another time`;
    router.push(`/patient/book?reschedule=${reminder.appointmentId}&message=${encodeURIComponent(message)}`);
  }

  const unread = reminders.filter((r) => !r.read).length;
  // Only reminders for visits that haven't happened yet are worth acting on
  const now = Date.now();

  return (
    <div ref={panelRef} className="relative">
      <button
        onClick={() => setOpen(!open)}
        aria-label={unread > 0 ? `Reminders, ${unread} new` : "Reminders"}
        aria-expanded={open}
        className="relative flex min-h-10 min-w-10 items-center justify-center rounded-full hover:bg-canvas"
      >
        <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8" />
          <path d="M10.3 20a2 2 0 0 0 3.4 0" />
        </svg>
        {unread > 0 && (
          <span className="absolute right-0.5 top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-[#c2410c] px-1 text-[10px] font-semibold text-white">
            {unread}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-12 z-20 flex w-[min(22rem,calc(100vw-2rem))] flex-col gap-2 rounded-3xl border border-line bg-white p-3 shadow-[0_20px_60px_-30px_rgba(12,74,110,0.45)]">
          <span className="eyebrow px-2 pt-1">Reminders</span>
          {reminders.length === 0 && <p className="px-2 pb-2 text-sm text-muted">Nothing yet. We remind you a day before each visit.</p>}
          {reminders.map((r) => {
            const upcoming = Date.parse(r.startsAt) > now;
            return (
              <div key={r.id} className={`flex flex-col gap-2 rounded-2xl px-3 py-3 ${r.read ? "" : "bg-[#f2f9fc]"}`}>
                <p className="text-sm leading-relaxed">
                  {!r.read && <span className="mr-1.5 inline-block h-2 w-2 rounded-full bg-tide align-middle" aria-label="New" />}
                  {r.message}
                </p>
                {upcoming && (
                  <div className="flex gap-2">
                    {!r.read && (
                      <button onClick={() => markRead(r)} className="min-h-9 rounded-full bg-ocean px-4 text-xs font-medium text-white hover:bg-ink">
                        Got it
                      </button>
                    )}
                    <button onClick={() => reschedule(r)} className="min-h-9 rounded-full border border-line px-4 text-xs hover:border-tide">
                      Reschedule with AI
                    </button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
