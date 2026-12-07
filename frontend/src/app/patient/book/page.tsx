"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";
import { PatientNav } from "@/components/PatientNav";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { errorMessage, formatDateTime } from "@/lib/format";
import type { AgentResponse, Appointment, BookingProposal } from "@/lib/types";

interface Turn {
  message: string;
  response?: AgentResponse;
  error?: string;
}

const EXAMPLES = [
  "Which dermatologists do you have?",
  "Does Dr. Rao have free time next Monday morning?",
  "What appointments do I have coming up?",
];

export default function BookPage() {
  return (
    <RequireRole role="PATIENT">
      <PatientNav />
      <BookingChat />
    </RequireRole>
  );
}

function BookingChat() {
  const [message, setMessage] = useState("");
  const [turns, setTurns] = useState<Turn[]>([]);
  const [busy, setBusy] = useState(false);

  async function send(text: string) {
    const trimmed = text.trim();
    if (!trimmed || busy) {
      return;
    }
    setBusy(true);
    setMessage("");
    setTurns((previous) => [...previous, { message: trimmed }]);

    let result: Turn;
    try {
      const response = await api<AgentResponse>("/agent/appointments", {
        method: "POST",
        body: { message: trimmed },
      });
      result = { message: trimmed, response };
    } catch (e) {
      result = { message: trimmed, error: errorMessage(e) };
    }
    setTurns((previous) => [...previous.slice(0, -1), result]);
    setBusy(false);
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    send(message);
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Book with the assistant</h1>
        <p className="mt-1 text-sm text-slate-600">
          Write the doctor (or kind of doctor), the day and the time in one message, for example:
          <span className="italic"> &quot;Book me with a dermatologist next Thursday at 10:00&quot;</span>.
          Nothing is booked until you press Confirm.
        </p>
      </div>

      {turns.length === 0 && (
        <div className="flex flex-wrap gap-2">
          {EXAMPLES.map((example) => (
            <button
              key={example}
              onClick={() => send(example)}
              className="rounded-full border border-slate-300 bg-white px-3 py-1 text-sm text-slate-700 hover:border-teal-500"
            >
              {example}
            </button>
          ))}
        </div>
      )}

      <ul className="space-y-6">
        {turns.map((turn, index) => (
          <li key={index} className="space-y-3">
            <p className="ml-auto max-w-xl rounded-lg bg-teal-600 px-4 py-2 text-white">{turn.message}</p>
            <AgentAnswer turn={turn} />
          </li>
        ))}
      </ul>

      <form onSubmit={handleSubmit} className="flex gap-2">
        <input
          value={message}
          onChange={(e) => setMessage(e.target.value)}
          maxLength={500}
          placeholder="e.g. Book Dr. Rao next Monday at 15:30"
          className="flex-1 rounded-md border border-slate-300 bg-white px-3 py-2"
        />
        <button
          type="submit"
          disabled={busy || !message.trim()}
          className="rounded-md bg-teal-600 px-5 py-2 font-medium text-white hover:bg-teal-700 disabled:opacity-50"
        >
          Send
        </button>
      </form>
    </div>
  );
}

function AgentAnswer({ turn }: { turn: Turn }) {
  if (turn.error) {
    return <p className="max-w-xl rounded-lg bg-red-50 px-4 py-3 text-red-700">{turn.error}</p>;
  }
  if (!turn.response) {
    return (
      <p className="max-w-xl text-sm text-slate-500">
        Checking doctors and free times… this can take a minute.
      </p>
    );
  }

  const { reply, proposal, steps } = turn.response;
  return (
    <div className="max-w-xl space-y-3">
      <div className="rounded-lg border border-slate-200 bg-white px-4 py-3">
        <p>{reply}</p>
        {steps.length > 0 && (
          <details className="mt-3 border-t border-slate-100 pt-2 text-xs text-slate-500">
            <summary className="cursor-pointer">What the assistant did ({steps.length} steps)</summary>
            <ol className="mt-2 list-decimal space-y-1 pl-5 font-mono">
              {steps.map((step, index) => (
                <li key={index}>{step}</li>
              ))}
            </ol>
          </details>
        )}
      </div>
      {proposal && <ProposalCard proposal={proposal} />}
    </div>
  );
}

// The human-in-the-loop step: the agent prepared this, only the patient can book it
function ProposalCard({ proposal }: { proposal: BookingProposal }) {
  const [state, setState] = useState<"idle" | "booking" | "booked" | "dismissed">("idle");
  const [error, setError] = useState<string | null>(null);

  async function confirm() {
    setState("booking");
    setError(null);
    try {
      // The same endpoint as any other booking: every backend check still applies
      await api<Appointment>("/appointments", {
        method: "POST",
        body: {
          patientId: proposal.patientId,
          doctorId: proposal.doctorId,
          startsAt: proposal.startsAt,
          durationMinutes: proposal.durationMinutes,
        },
      });
      setState("booked");
    } catch (e) {
      // e.g. 409 if someone else booked the slot in the meantime
      setError(errorMessage(e));
      setState("idle");
    }
  }

  if (state === "dismissed") {
    return <p className="text-sm text-slate-500">Not booked.</p>;
  }

  return (
    <div className="rounded-lg border-2 border-teal-200 bg-teal-50 px-4 py-4">
      <p className="text-xs font-medium uppercase tracking-wide text-teal-700">
        {state === "booked" ? "Booked" : "Prepared, not booked yet"}
      </p>
      <p className="mt-1 text-lg font-medium">{proposal.doctorName}</p>
      <p className="text-slate-700">
        {formatDateTime(proposal.startsAt)} · {proposal.durationMinutes} minutes
      </p>

      {error && <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}

      {state === "booked" ? (
        <p className="mt-3 text-sm text-teal-800">
          Your appointment is booked.{" "}
          <Link href="/patient" className="font-medium underline">
            See my appointments
          </Link>
        </p>
      ) : (
        <div className="mt-4 flex gap-3">
          <button
            onClick={confirm}
            disabled={state === "booking"}
            className="rounded-md bg-teal-600 px-4 py-2 font-medium text-white hover:bg-teal-700 disabled:opacity-50"
          >
            {state === "booking" ? "Booking…" : "Confirm"}
          </button>
          <button
            onClick={() => setState("dismissed")}
            disabled={state === "booking"}
            className="rounded-md border border-slate-300 bg-white px-4 py-2 text-slate-700 hover:bg-slate-50"
          >
            Not now
          </button>
        </div>
      )}
    </div>
  );
}