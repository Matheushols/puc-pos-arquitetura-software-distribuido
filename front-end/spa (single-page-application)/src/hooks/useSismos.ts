import { useQuery, useQueryClient, type Query } from '@tanstack/react-query';
import { buscarFeed, type Janela } from '../api/usgs';
import type { FeedSismos } from '../api/tipos';

/** The USGS regenerates its feeds every minute. */
export const INTERVALO_POLLING_MS = 60_000;
const EXPOENTE_MAXIMO_RECUO = 3;
/** Quick retries inside one cycle; the polling interval handles the long backoff. */
const TENTATIVAS_POR_CICLO = 2;

export const chaveFeed = (janela: Janela) => ['feed', janela] as const;

/** Exponential backoff while the feed keeps failing: 1, 2, 4, then 8 minutes. */
export function intervaloComRecuo(falhasConsecutivas: number): number {
  return INTERVALO_POLLING_MS * 2 ** Math.min(falhasConsecutivas, EXPOENTE_MAXIMO_RECUO);
}

interface EstadoCiclos {
  errorUpdateCount: number;
  dataUpdatedAt: number;
  errorUpdatedAt: number;
}

/* errorUpdateCount grows once per failed polling cycle (after retries) and
   never resets, so the count at the last success is kept as a baseline. */
const falhasNoUltimoSucesso = new WeakMap<object, number>();

export function contarFalhasConsecutivas(chave: object, estado: EstadoCiclos): number {
  if (estado.dataUpdatedAt >= estado.errorUpdatedAt) {
    falhasNoUltimoSucesso.set(chave, estado.errorUpdateCount);
  }
  return estado.errorUpdateCount - (falhasNoUltimoSucesso.get(chave) ?? 0);
}

export function useSismos(janela: Janela) {
  const queryClient = useQueryClient();
  const chave = chaveFeed(janela);

  return useQuery({
    queryKey: chave,
    queryFn: async ({ signal }) => {
      const novo = await buscarFeed(janela, signal);
      const anterior = queryClient.getQueryData<FeedSismos>(chave);
      // Same generation instant means nothing changed: keep the old
      // reference so no component re-renders.
      return anterior?.geradoEm === novo.geradoEm ? anterior : novo;
    },
    staleTime: INTERVALO_POLLING_MS,
    retry: TENTATIVAS_POR_CICLO,
    refetchInterval: (query: Query<FeedSismos>) =>
      intervaloComRecuo(contarFalhasConsecutivas(query, query.state)),
    // TanStack Query already pauses polling in background tabs; stated on purpose.
    refetchIntervalInBackground: false,
  });
}
