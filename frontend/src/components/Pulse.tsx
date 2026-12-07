"use client";

import { useId } from "react";

const WIDTH = 720;
const MID = 20;
// One heartbeat: up, down, up, settle. Ends back on the middle line.
const BEAT = "l6 -14 l8 30 l7 -22 l5 6";
const BEAT_WIDTH = 26;

// A flat line from `from` to `to`, with a beat in the middle of every slot that fits inside
function trace(from: number, to: number, beats: number): string {
  const slot = WIDTH / beats;
  let d = `M${from} ${MID}`;
  for (let i = 0; i < beats; i++) {
    const start = i * slot + slot / 2 - BEAT_WIDTH / 2;
    if (start >= from && start + BEAT_WIDTH <= to) {
      d += ` H${start} ${BEAT}`;
    }
  }
  return `${d} H${to}`;
}

interface PulseProps {
  beats?: number;
  // How many beats are "done" (coloured); the rest is a dashed line. Default: all.
  done?: number;
  animate?: boolean;
  // "dark" uses brighter colours for dark backgrounds
  tone?: "light" | "dark";
  className?: string;
}

export function Pulse({ beats = 3, done, animate = false, tone = "light", className }: PulseProps) {
  // A unique id per line, so two lines on one page don't share a gradient
  const gradientId = `pulse-${useId().replace(/[^a-zA-Z0-9_-]/g, "")}`;
  const split = (WIDTH / beats) * (done ?? beats);
  const colors = tone === "dark" ? ["#7dd3fc", "#67e8f9", "#5eead4"] : ["#38bdf8", "#22d3ee", "#2dd4bf"];

  return (
    <svg viewBox={`0 0 ${WIDTH} 40`} className={className} fill="none" aria-hidden="true">
      <defs>
        <linearGradient id={gradientId} x1="0" x2="1">
          <stop offset="0" stopColor={colors[0]} />
          <stop offset="0.6" stopColor={colors[1]} />
          <stop offset="1" stopColor={colors[2]} />
        </linearGradient>
      </defs>
      {split > 0 && (
        <path
          d={trace(0, split, beats)}
          stroke={`url(#${gradientId})`}
          strokeWidth={2}
          strokeLinecap="round"
          strokeLinejoin="round"
          className={animate ? "pulse-draw" : undefined}
        />
      )}
      {split < WIDTH && (
        <path
          d={trace(split, WIDTH, beats)}
          stroke="#bfdce8"
          strokeWidth={1.5}
          strokeDasharray="3 5"
          strokeLinecap="round"
        />
      )}
    </svg>
  );
}

// The small logo mark
export function PulseIcon({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" className={className} fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M3 12h4l2-5 4 10 2-5h6" />
    </svg>
  );
}

// The little heartbeat arrow on buttons
export function PulseArrow({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 30 12" className={className} fill="none" stroke="currentColor" strokeWidth={1.6} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M1 6h8l2-4 3 8 2-4h13" />
    </svg>
  );
}