"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { Pulse } from "@/components/Pulse";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { errorMessage } from "@/lib/format";
import type { AskResponse } from "@/lib/types";
import { useStoredState } from "@/lib/useStoredState";

interface Exchange {
  question: string;
  response?: AskResponse;
  error?: string;
}

const EXAMPLES = [
  "What are the visiting hours at the cardiology ward?",
  "Is the pharmacy open at night?",
  "How early should I arrive for my appointment?",
];

const INTERRUPTED = "You left the page before the answer arrived. Please ask again.";

// A question still waiting when the page was left will never get its answer
function revive(exchanges: Exchange[]): Exchange[] {
  return exchanges.map((e) => (e.response || e.error ? e : { ...e, error: INTERRUPTED }));
}

export default function AssistantPage() {
  return (
    <RequireRole role="PATIENT">
      <AssistantChat />
    </RequireRole>
  );
}

function AssistantChat() {
  const { session } = useAuth();
  const [exchanges, setExchanges] = useStoredState<Exchange[]>(
    `ehealth.chat.assistant.${session?.patientId}`,
    [],
    revive,
  );
  const [question, setQuestion] = useState("");
  const endRef = useRef<HTMLDivElement>(null);
  const busy = exchanges.some((e) => !e.response && !e.error);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [exchanges.length]);

  async function ask(text: string) {
    const trimmed = text.trim();
    if (!trimmed || busy) {
      return;
    }
    setQuestion("");
    setExchanges((previous) => [...previous, { question: trimmed }]);

    let result: Partial<Exchange>;
    try {
      const response = await api<AskResponse>("/assistant/ask", { method: "POST", body: { question: trimmed } });
      result = { response };
    } catch (e) {
      result = { error: errorMessage(e) };
    }
    // Fill in the last (pending) exchange with its answer
    setExchanges((previous) => previous.map((e, i) => (i === previous.length - 1 ? { ...e, ...result } : e)));
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    ask(question);
  }

  return (
    <div className="mx-auto flex w-full max-w-3xl flex-col gap-6">
      <section className="flex flex-col items-center gap-2.5 text-center">
        <span className="eyebrow">Ask the hospital · answers with sources</span>
        <h1 className="text-4xl font-light leading-[1.04] tracking-[-0.03em] sm:text-5xl">
          What would you like <span className="text-wave">to know?</span>
        </h1>
        <p className="max-w-xl text-sm leading-relaxed text-muted">
          Answers come only from the hospital&apos;s own documents, and every answer shows where it came from.
          For medical questions, please ask your doctor.
        </p>
      </section>

      {exchanges.length === 0 && (
        <div className="flex flex-wrap justify-center gap-2">
          {EXAMPLES.map((example) => (
            <button
              key={example}
              onClick={() => ask(example)}
              className="min-h-10 rounded-full border border-line bg-white px-4 text-sm hover:border-tide"
            >
              {example}
            </button>
          ))}
        </div>
      )}

      <ul className="flex flex-col gap-5">
        {exchanges.map((exchange, index) => (
          <li key={index} className="flex flex-col gap-3">
            <p className="max-w-[80%] self-end rounded-[22px_22px_6px_22px] bg-ocean px-5 py-3 leading-relaxed text-white">
              {exchange.question}
            </p>
            <Answer exchange={exchange} />
          </li>
        ))}
      </ul>
      {/* The scroll margin keeps the newest message above the sticky input bar */}
      <div ref={endRef} className="scroll-mb-28" />

      <form
        onSubmit={handleSubmit}
        className="sticky bottom-4 flex gap-2 rounded-full border border-line bg-white/95 py-2 pl-6 pr-2 shadow-[0_12px_40px_-24px_rgba(12,74,110,0.45)] backdrop-blur"
      >
        <label htmlFor="assistant-question" className="sr-only">
          Question for the hospital assistant
        </label>
        <input
          id="assistant-question"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          maxLength={500}
          placeholder="e.g. Can I bring food for a patient?"
          className="min-h-11 min-w-0 flex-1 bg-transparent outline-none"
        />
        <button
          type="submit"
          disabled={busy || !question.trim()}
          className="min-h-11 rounded-full bg-ocean px-6 font-medium text-white hover:bg-ink disabled:opacity-40"
        >
          Ask
        </button>
      </form>

      {exchanges.length > 0 && !busy && (
        <button onClick={() => setExchanges([])} className="min-h-11 self-center text-sm text-muted hover:text-ink">
          Clear conversation
        </button>
      )}
    </div>
  );
}

function Answer({ exchange }: { exchange: Exchange }) {
  if (exchange.error) {
    return <p className="rounded-2xl bg-red-50 px-5 py-3 text-red-700">{exchange.error}</p>;
  }
  if (!exchange.response) {
    // The model runs on a CPU, so an answer can take up to a minute
    return (
      <div className="flex flex-col gap-2 rounded-3xl border border-line bg-white px-6 py-5">
        <Pulse beats={3} animate className="h-9 w-full" />
        <p className="text-sm text-muted">Looking through the hospital&apos;s documents…</p>
      </div>
    );
  }

  const { answer, grounded, sources } = exchange.response;
  return (
    <div className="flex flex-col gap-4 rounded-3xl border border-line bg-white px-6 py-5">
      <p className="font-light leading-relaxed">{answer}</p>
      {grounded ? (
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
      )}
    </div>
  );
}
