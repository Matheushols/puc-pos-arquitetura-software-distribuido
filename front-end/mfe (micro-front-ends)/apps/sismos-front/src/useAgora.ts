import { useEffect, useState } from "react";

/** Current time, refreshed on an interval so relative times ("6 min ago") keep moving. */
export function useAgora(intervaloMs = 30_000): number {
  const [agora, setAgora] = useState(Date.now);

  useEffect(() => {
    const intervalo = window.setInterval(() => setAgora(Date.now()), intervaloMs);
    return () => window.clearInterval(intervalo);
  }, [intervaloMs]);

  return agora;
}
