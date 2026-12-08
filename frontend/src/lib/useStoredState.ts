"use client";

import { useEffect, useState, type Dispatch, type SetStateAction } from "react";

// Like useState, but the value is kept in sessionStorage under `key`, so it survives
// switching pages. Session storage belongs to this browser tab: it is cleared when the
// tab closes, and on logout (clearSession in api.ts removes every "ehealth." key).
// `revive` can repair a value read back from storage, e.g. a request that never finished.
export function useStoredState<T>(
  key: string,
  initial: T,
  revive: (stored: T) => T = (stored) => stored,
): [T, Dispatch<SetStateAction<T>>] {
  const [value, setValue] = useState<T>(() => {
    if (typeof window === "undefined") {
      return initial;
    }
    try {
      const raw = sessionStorage.getItem(key);
      return raw ? revive(JSON.parse(raw) as T) : initial;
    } catch {
      return initial;
    }
  });

  useEffect(() => {
    try {
      sessionStorage.setItem(key, JSON.stringify(value));
    } catch {
      // Storage full or blocked: the page still works, it just won't remember
    }
  }, [key, value]);

  return [value, setValue];
}
