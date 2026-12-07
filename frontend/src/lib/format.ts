import { ApiError } from "./api";

// The backend stores every time in UTC. We always show the hospital's own clock,
// whatever time zone the visitor's computer is set to.
const HOSPITAL_ZONE = "Asia/Kolkata";
const HOSPITAL_OFFSET = "+05:30";

const dateTime = new Intl.DateTimeFormat("en-IN", {
  timeZone: HOSPITAL_ZONE,
  weekday: "short",
  day: "numeric",
  month: "short",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

const timeOnly = new Intl.DateTimeFormat("en-IN", {
  timeZone: HOSPITAL_ZONE,
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

const dayHeading = new Intl.DateTimeFormat("en-IN", {
  timeZone: "UTC",
  weekday: "long",
  day: "numeric",
  month: "long",
});

// "en-CA" happens to write dates as YYYY-MM-DD, which is what we need
const isoDate = new Intl.DateTimeFormat("en-CA", { timeZone: HOSPITAL_ZONE });

export function formatDateTime(iso: string): string {
  return dateTime.format(new Date(iso));
}

export function formatTime(iso: string): string {
  return timeOnly.format(new Date(iso));
}

// "2026-12-08" -> "Tuesday, 8 December"
export function formatDay(date: string): string {
  return dayHeading.format(new Date(`${date}T00:00:00Z`));
}

// Today's date at the hospital, as YYYY-MM-DD
export function hospitalToday(): string {
  return isoDate.format(new Date());
}

// The hospital date (YYYY-MM-DD) of a moment in time
export function hospitalDateOf(iso: string): string {
  return isoDate.format(new Date(iso));
}

// Plain calendar arithmetic on YYYY-MM-DD dates
export function addDays(date: string, days: number): string {
  const d = new Date(`${date}T00:00:00Z`);
  d.setUTCDate(d.getUTCDate() + days);
  return d.toISOString().slice(0, 10);
}

export function mondayOf(date: string): string {
  const day = new Date(`${date}T00:00:00Z`).getUTCDay();
  // getUTCDay: Sunday = 0, Monday = 1 ... so Monday is 0 steps back, Sunday 6
  return addDays(date, -((day + 6) % 7));
}

// Midnight at the start of a hospital date, as an exact UTC moment for the API
export function startOfHospitalDay(date: string): string {
  return new Date(`${date}T00:00:00${HOSPITAL_OFFSET}`).toISOString();
}

// A message that is safe to show on screen, whatever went wrong
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message;
  }
  return "Something went wrong. Please try again.";
}