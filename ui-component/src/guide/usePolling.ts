import { useEffect } from "react";

const SECONDS = 3;

/** Loads again every few seconds while something is still running. */
export function usePolling(running: boolean, reload: () => void) {
  useEffect(() => {
    if (!running) return;
    const timer = setInterval(reload, SECONDS * 1000);
    return () => clearInterval(timer);
  }, [running, reload]);
}
