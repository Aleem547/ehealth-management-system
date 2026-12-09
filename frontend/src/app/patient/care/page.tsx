"use client";

import { Suspense, useEffect, useRef, useState, type FormEvent } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Pulse, PulseArrow } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { errorMessage, formatDay, formatTime, hospitalDateOf } from "@/lib/format";
import type { Appointment, BookingProposal, CareResponse, CareRoute } from "@/lib/types";
import { useStoredState } from "@/lib/useStoredState";

type ProposalState = "open" | "booked" | "dismissed";

interface Turn {
  message: string;
  response?: CareResponse;
  error?: string;
  // Remembered too, so a booked proposal can't be confirmed twice after coming back
  proposalState?: ProposalState;
}

const EXAMPLES = [
  "Book me with a skin doctor next Monday at 10:00",
  "What are the visiting hours on the cardiology ward?",
  "What appointments do I have coming up?",
  "How do I cancel an appointment?",
];

const INTERRUPTED = "You left the page before the answer arrived. Please send it again.";

// A turn still waiting when the page was left will never get its answer
function revive(turns: Turn[]): Turn[] {
  return turns.map((turn) => (turn.response || turn.error ? turn : { ...turn, error: INTERRUPTED }));
}

export default function CarePage() {
  return (
    <RequireRole role="PATIENT">
      <Suspense fallback={<p className="text-muted">Loading…</p>}>
        <CareChat />
      </Suspense>
    </RequireRole>
  );
}

// One help chat: the backend routes each message to the booking agent or the hospital assistant
function CareChat() {
  const { session } = useAuth();
  const [turns, setTurns] = useStoredState<Turn[]>(`ehealth.chat.care.${session?.patientId}`, [], revive);
  // A reminder's "Reschedule with AI" arrives as ?message=...: ready to send, not sent yet
  const searchParams = useSearchParams();
  const [message, setMessage] = useState(() => searchParams.get("message")?.slice(0, 500) ?? "");
  // The visit being moved (from a reminder's "Reschedule with AI"), kept while the patient chats
  const [reschedule, setReschedule] = useStoredState<number | null>(
    `ehealth.chat.care.reschedule.${session?.patientId}`,
    null,
  );

  useEffect(() => {
    const fromLink = Number(searchParams.get("reschedule"));
    if (Number.isInteger(fromLink) && fromLink > 0) {
      setReschedule(fromLink);
    }
    // Only when the page opens from a link
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  const endRef = useRef<HTMLDivElement>(null);
  // Waiting for an answer = the last turn has neither a response nor an error yet
  const busy = turns.some((turn) => !turn.response && !turn.error);

  // Keep the newest message in view
  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [turns.length]);

  async function send(text: string) {
    const trimmed = text.trim();
    if (!trimmed || busy) {
      return;
    }
    setMessage("");
    // The last 3 finished exchanges, so a short answer like "Thursday at 10" is understood
    const history = turns
      .filter((turn) => turn.response)
      .slice(-3)
      .flatMap((turn) => [
        { speaker: "PATIENT", text: turn.message },
        { speaker: "ASSISTANT", text: turn.response!.reply.slice(0, 1000) },
      ]);
    // Where the last answer came from, so "Thursday at 11" stays in a booking conversation
    const lastRoute: CareRoute | null = turns.filter((turn) => turn.response).at(-1)?.response?.route ?? null;
    setTurns((previous) => [...previous, { message: trimmed }]);

    let result: Partial<Turn>;
    try {
      const response = await api<CareResponse>("/care", {
        method: "POST",
        body: { message: trimmed, history, lastRoute, rescheduleAppointmentId: reschedule },
      });
      result = { response, proposalState: response.proposal ? "open" : undefined };
    } catch (e) {
      result = { error: errorMessage(e) };
    }
    setTurns((previous) => previous.map((turn, i) => (i === previous.length - 1 ? { ...turn, ...result } : turn)));
  }

  function setProposalState(index: number, state: ProposalState) {
    // Once the move is confirmed, the chat is no longer about moving that visit
    if (state === "booked" && turns[index]?.response?.proposal?.replacesAppointmentId) {
      setReschedule(null);
    }
    setTurns((previous) => previous.map((turn, i) => (i === index ? { ...turn, proposalState: state } : turn)));
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    send(message);
  }

  return (
    <div className="mx-auto flex w-full max-w-3xl flex-col gap-6">
      <section className="flex flex-col items-center gap-2.5 text-center">
        <span className="eyebrow">AI booking · booking and help in one place</span>
        <h1 className="text-4xl font-light leading-[1.04] tracking-[-0.03em] sm:text-5xl">
          How can we <span className="text-wave">help today?</span>
        </h1>
        <p className="max-w-xl text-sm leading-relaxed text-muted">
          Book or move a visit, ask about the hospital, or ask how to use the app. Nothing is booked until you press
          Confirm, and answers about the hospital show where they came from. Prefer to choose yourself?{" "}
          <Link href="/patient/new" className="text-deep hover:underline">
            Pick a time
          </Link>
          .
        </p>
      </section>

      {reschedule && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[#f3d9a6] bg-[#fff8eb] px-5 py-3 text-sm">
          <span>
            <span className="font-medium">Moving a visit.</span> Your current time stays booked until you confirm a new
            one.
          </span>
          <button onClick={() => setReschedule(null)} className="min-h-11 text-muted hover:text-ink">
            Stop moving
          </button>
        </div>
      )}

      {turns.length === 0 && (
        <div className="flex flex-wrap justify-center gap-2">
          {EXAMPLES.map((example) => (
            <button
              key={example}
              onClick={() => send(example)}
              className="min-h-10 rounded-full border border-line bg-white px-4 text-sm hover:border-tide"
            >
              {example}
            </button>
          ))}
        </div>
      )}

      <ul className="flex flex-col gap-5">
        {turns.map((turn, index) => (
          <li key={index} className="flex flex-col gap-3">
            <p className="max-w-[80%] self-end rounded-[22px_22px_6px_22px] bg-ocean px-5 py-3 leading-relaxed text-white">
              {turn.message}
            </p>
            <AgentAnswer turn={turn} onProposalChange={(state) => setProposalState(index, state)} />
          </li>
        ))}
      </ul>
      {/* The scroll margin keeps the newest message above the sticky input bar */}
      <div ref={endRef} className="scroll-mb-28" />

      <form
        onSubmit={handleSubmit}
        className="sticky bottom-4 flex gap-2 rounded-full border border-line bg-white/95 py-2 pl-6 pr-2 shadow-[0_12px_40px_-24px_rgba(12,74,110,0.45)] backdrop-blur"
      >
        <label htmlFor="agent-message" className="sr-only">
          Message to the AI assistant
        </label>
        <input
          id="agent-message"
          value={message}
          onChange={(e) => setMessage(e.target.value)}
          maxLength={500}
          placeholder="e.g. A dentist next Thursday morning, or: is the pharmacy open at night?"
          className="min-h-11 min-w-0 flex-1 bg-transparent outline-none"
        />
        <button
          type="submit"
          disabled={busy || !message.trim()}
          className="min-h-11 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink disabled:opacity-40"
        >
          Send
        </button>
      </form>

      {turns.length > 0 && !busy && (
        <button onClick={() => setTurns([])} className="min-h-11 self-center text-sm text-muted hover:text-ink">
          Clear conversation
        </button>
      )}
    </div>
  );
}

// "searchDoctors(Rahul Verma)" -> { tool: "Search doctors", args: "Rahul Verma", note: "" }
// "proposeBooking(3, 2026-12-09, 11:00) [completed by the system]" -> note: "completed by the system"
function parseStep(step: string): { tool: string; args: string; note: string } {
  const open = step.indexOf("(");
  const close = step.lastIndexOf(")");
  const name = open > 0 ? step.slice(0, open) : step;
  const args = open > 0 && close > open ? step.slice(open + 1, close) : "";
  const note = close > open ? step.slice(close + 1).trim().replace(/^\[|\]$/g, "") : "";
  const words = name.replace(/([A-Z])/g, " $1").toLowerCase();
  return { tool: words.charAt(0).toUpperCase() + words.slice(1), args, note };
}

function AgentAnswer({ turn, onProposalChange }: { turn: Turn; onProposalChange: (state: ProposalState) => void }) {
  if (turn.error) {
    return <p className="rounded-2xl bg-red-50 px-5 py-3 text-red-700">{turn.error}</p>;
  }
  if (!turn.response) {
    return (
      <div className="flex flex-col gap-2 rounded-3xl border border-line bg-white px-6 py-5">
        <Pulse beats={3} animate className="h-9 w-full" />
        <p className="text-sm text-muted">Working on it… this can take a few seconds.</p>
      </div>
    );
  }

  const { reply, proposal, route, sources, grounded } = turn.response;
  // The first step says how the message was routed; the rest are the agent's tool calls
  const steps = turn.response.steps.filter((step) => !step.startsWith("route "));
  return (
    <div className="flex flex-col gap-5 rounded-3xl border border-line bg-white px-6 py-5">
      {steps.length > 0 && (
        <div className="flex flex-col gap-2">
          <Pulse beats={Math.min(steps.length, 6)} className="h-9 w-full" />
          <ol className="grid gap-x-5 gap-y-3 sm:grid-cols-3">
            {steps.map((step, index) => {
              const { tool, args, note } = parseStep(step);
              return (
                <li key={index} className="flex min-w-0 flex-col gap-0.5">
                  <span className="eyebrow text-deep">
                    0{index + 1} {tool}
                  </span>
                  <span className="truncate font-mono text-xs text-muted" title={args}>
                    {args}
                  </span>
                  {note && (
                    <span className="self-start rounded-full bg-[#e6f6f3] px-2 py-0.5 text-[11px] text-lagoon">{note}</span>
                  )}
                </li>
              );
            })}
          </ol>
        </div>
      )}

      <span className="eyebrow self-start text-deep">
        {route === "BOOKING" ? "Booking assistant" : "Hospital assistant"}
      </span>

      <p className={`font-light leading-relaxed ${steps.length > 0 ? "border-t border-line-soft pt-4" : ""}`}>{reply}</p>

      {route === "QUESTION" &&
        (grounded ? (
          <ol className="flex flex-col gap-2 border-t border-line-soft pt-4">
            {sources.map((source) => (
              <li key={source.number} className="flex items-baseline gap-3 text-sm">
                <span className="font-mono text-xs text-deep">[{source.number}]</span>
                <span>{source.section}</span>
                <span className="font-mono text-[11px] text-muted">{source.source}</span>
              </li>
            ))}
          </ol>
        ) : (
          <p className="border-t border-line-soft pt-3 font-mono text-[11px] uppercase tracking-[0.12em] text-[#8a5a00]">
            Not from a hospital document
          </p>
        ))}

      {proposal && (
        <ProposalCard proposal={proposal} state={turn.proposalState ?? "open"} onChange={onProposalChange} />
      )}
    </div>
  );
}

// The human-in-the-loop step: the agent prepared this, only the patient can book it
function ProposalCard({
  proposal,
  state,
  onChange,
}: {
  proposal: BookingProposal;
  state: ProposalState;
  onChange: (state: ProposalState) => void;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      // The same endpoints as any other booking or move: every backend check still applies
      if (proposal.replacesAppointmentId) {
        // Cancels the old visit and books this one together, or does neither
        await api<Appointment>(`/appointments/${proposal.replacesAppointmentId}/reschedule`, {
          method: "POST",
          body: {
            doctorId: proposal.doctorId,
            startsAt: proposal.startsAt,
            durationMinutes: proposal.durationMinutes,
          },
        });
      } else {
        await api<Appointment>("/appointments", {
          method: "POST",
          body: {
            patientId: proposal.patientId,
            doctorId: proposal.doctorId,
            startsAt: proposal.startsAt,
            durationMinutes: proposal.durationMinutes,
          },
        });
      }
      onChange("booked");
    } catch (e) {
      // e.g. 409 if someone else booked the slot in the meantime
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  if (state === "dismissed") {
    return <p className="text-sm text-muted">Not booked.</p>;
  }

  const booked = state === "booked";
  const details = [
    { label: "Doctor", value: proposal.doctorName },
    { label: "Day", value: formatDay(hospitalDateOf(proposal.startsAt)) },
    { label: "Time", value: `${formatTime(proposal.startsAt)} · ${proposal.durationMinutes} min` },
  ];
  const moving = proposal.replacesStartsAt !== null && proposal.replacesStartsAt !== undefined;

  return (
    <div className="flex flex-col gap-4 rounded-2xl border border-line bg-[#f2f9fc] p-5">
      <div className="flex items-center justify-between gap-3">
        <span className="font-semibold">{moving ? "Move proposal" : "Booking proposal"}</span>
        <span
          className={`font-mono text-[11px] uppercase tracking-[0.12em] ${booked ? "text-[#2f8a5e]" : "text-[#8a5a00]"}`}
        >
          {booked ? "Booked" : "Not booked yet"}
        </span>
      </div>

      <dl className="grid gap-4 sm:grid-cols-3">
        {details.map((detail) => (
          <div key={detail.label} className="flex flex-col gap-1">
            <dt className="eyebrow">{detail.label}</dt>
            <dd>{detail.value}</dd>
          </div>
        ))}
      </dl>

      {moving && (
        <p className="text-sm text-muted">
          Replaces your visit on {formatDay(hospitalDateOf(proposal.replacesStartsAt!))} at{" "}
          {formatTime(proposal.replacesStartsAt!)}. {booked ? "That time is now cancelled." : "It stays booked until you confirm."}
        </p>
      )}

      {error && <p className="rounded-xl bg-red-50 px-4 py-2 text-sm text-red-700">{error}</p>}

      {booked ? (
        <p className="text-sm">
          {moving ? "Your visit is moved." : "Your appointment is booked."}{" "}
          <Link href="/patient" className="font-medium text-deep hover:underline">
            See my appointments
          </Link>
        </p>
      ) : (
        <div className="flex flex-wrap gap-2.5">
          <button
            onClick={confirm}
            disabled={busy}
            className="inline-flex min-h-12 items-center gap-2.5 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink disabled:opacity-50"
          >
            {busy ? (moving ? "Moving…" : "Booking…") : moving ? "Confirm move" : "Confirm booking"}
            {!busy && <PulseArrow className="h-3 w-5" />}
          </button>
          <button
            onClick={() => onChange("dismissed")}
            disabled={busy}
            className="min-h-12 rounded-full border border-line bg-white px-5 hover:border-tide"
          >
            Not now
          </button>
        </div>
      )}
    </div>
  );
}
