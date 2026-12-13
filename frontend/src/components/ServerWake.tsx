"use client";

import { useEffect, useState } from "react";
import { Pulse } from "@/components/Pulse";

// The free online server goes to sleep after 15 quiet minutes and takes a few
// minutes to wake up. Instead of failing silently, the site checks the server's
// health on every visit and, while it's asleep, says so and keeps checking.
// Locally the server is always awake, so this never shows.

type State = "checking" | "waking" | "awake";

// Show the message only if the first check takes longer than this
const QUIET_FOR_MS = 2_500;
const CHECK_EVERY_MS = 5_000;

async function isAwake(): Promise<boolean> {
  try {
    const response = await fetch("/healthz", { cache: "no-store" });
    if (!response.ok) {
      return false;
    }
    const body = await response.json();
    return body?.status === "UP";
  } catch {
    return false;
  }
}

export function ServerWake() {
  const [state, setState] = useState<State>("checking");
  const [seconds, setSeconds] = useState(0);

  useEffect(() => {
    let stopped = false;
    const started = Date.now();
    const showMessage = setTimeout(() => {
      if (!stopped) setState((s) => (s === "checking" ? "waking" : s));
    }, QUIET_FOR_MS);
    const clock = setInterval(() => setSeconds(Math.round((Date.now() - started) / 1000)), 1000);

    async function check() {
      while (!stopped) {
        if (await isAwake()) {
          stopped = true;
          setState("awake");
          return;
        }
        setState("waking");
        await new Promise((resolve) => setTimeout(resolve, CHECK_EVERY_MS));
      }
    }
    check();

    return () => {
      stopped = true;
      clearTimeout(showMessage);
      clearInterval(clock);
    };
  }, []);

  if (state !== "waking") {
    return null;
  }

  return (
    <div
      role="status"
      className="fixed inset-x-0 top-0 z-50 flex justify-center px-4 pt-4"
    >
      <div className="w-full max-w-xl rounded-2xl border border-line bg-white/95 px-6 py-4 shadow-lg backdrop-blur">
        <p className="eyebrow">Free demo server · waking up</p>
        <p className="mt-1 text-ink">
          The server sleeps when nobody is using it. It usually wakes up in 1 to 3 minutes,
          and this page will be ready on its own.
        </p>
        <div className="mt-3 flex items-center gap-4">
          <div className="flex-1">
            <Pulse beats={4} animate className="h-6 w-full" />
          </div>
          <span className="font-mono text-sm text-muted">{seconds}s</span>
        </div>
      </div>
    </div>
  );
}
