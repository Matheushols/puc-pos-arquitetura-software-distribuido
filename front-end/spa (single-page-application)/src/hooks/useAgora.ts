import { useEffect, useState } from 'react';

/** Current time, refreshed on an interval, for "x seconds ago" labels. */
export function useAgora(intervaloMs = 1_000): number {
  const [agora, definirAgora] = useState(() => Date.now());

  useEffect(() => {
    const temporizador = window.setInterval(() => definirAgora(Date.now()), intervaloMs);
    return () => window.clearInterval(temporizador);
  }, [intervaloMs]);

  return agora;
}
