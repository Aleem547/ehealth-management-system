"use client";

import { useState, type FormEvent } from "react";
import { PatientNav } from "@/components/PatientNav";
import { RequireRole } from "@/components/RequireRole";
import { api } from "@/lib/api";
import { errorMessage } from "@/lib/format";
import type { AskResponse } from "@/lib/types";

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

export default function AssistantPage() {
  return (
    <RequireRole role="PATIENT">
      <PatientNav />
      <AssistantChat />
    </RequireRole>
  );
}

function AssistantChat() {
  const [question, setQuestion] = useState("");
  const [exchanges, setExchanges] = useState<Exchange[]>([]);
  const [busy, setBusy] = useState(false);

  async function ask(text: string) {
    const trimmed = text.trim();
    if (!trimmed || busy) {
      return;
    }
    setBusy(true);
    setQuestion("");
    setExchanges((previous) => [...previous, { question: trimmed }]);

    let result: Exchange;
    try {
      const response = await api<AskResponse>("/assistant/ask", { method: "POST", body: { question: trimmed } });
      result = { question: trimmed, response };
    } catch (e) {
      result = { question: trimmed, error: errorMessage(e) };
    }
    // Replace the last (pending) exchange with its answer
    setExchanges((previous) => [...previous.slice(0, -1), result]);
    setBusy(false);
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    ask(question);
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Ask about hospital policies</h1>
        <p className="mt-1 text-sm text-slate-600">
          Answers come only from the hospital&apos;s documents, with sources. For medical questions,
          please ask your doctor.
        </p>
      </div>

      {exchanges.length === 0 && (
        <div className="flex flex-wrap gap-2">
          {EXAMPLES.map((example) => (
            <button
              key={example}
              onClick={() => ask(example)}
              className="rounded-full border border-slate-300 bg-white px-3 py-1 text-sm text-slate-700 hover:border-teal-500"
            >
              {example}
            </button>
          ))}
        </div>
      )}

      <ul className="space-y-6">
        {exchanges.map((exchange, index) => (
          <li key={index} className="space-y-3">
            <p className="ml-auto max-w-xl rounded-lg bg-teal-600 px-4 py-2 text-white">{exchange.question}</p>
            <Answer exchange={exchange} />
          </li>
        ))}
      </ul>

      <form onSubmit={handleSubmit} className="flex gap-2">
        <input
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          maxLength={500}
          placeholder="Type your question…"
          className="flex-1 rounded-md border border-slate-300 bg-white px-3 py-2"
        />
        <button
          type="submit"
          disabled={busy || !question.trim()}
          className="rounded-md bg-teal-600 px-5 py-2 font-medium text-white hover:bg-teal-700 disabled:opacity-50"
        >
          Ask
        </button>
      </form>
    </div>
  );
}

function Answer({ exchange }: { exchange: Exchange }) {
  if (exchange.error) {
    return <p className="max-w-xl rounded-lg bg-red-50 px-4 py-3 text-red-700">{exchange.error}</p>;
  }
  if (!exchange.response) {
    // The model runs on a CPU, so an answer can take up to a minute
    return <p className="max-w-xl text-sm text-slate-500">Looking through the hospital&apos;s documents…</p>;
  }

  const { answer, grounded, sources } = exchange.response;
  return (
    <div className="max-w-xl rounded-lg border border-slate-200 bg-white px-4 py-3">
      <p>{answer}</p>
      {grounded ? (
        <ul className="mt-3 space-y-1 border-t border-slate-100 pt-2 text-xs text-slate-500">
          {sources.map((source) => (
            <li key={source.number}>
              [{source.number}] {source.source} · {source.section}
            </li>
          ))}
        </ul>
      ) : (
        <p className="mt-2 text-xs text-amber-700">Not from a hospital document.</p>
      )}
    </div>
  );
}