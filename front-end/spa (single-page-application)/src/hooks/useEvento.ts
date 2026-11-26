import { useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';
import { buscarEvento, ErroFeed, urlDetalhePadrao } from '../api/usgs';
import type { FeedSismos, Sismo } from '../api/tipos';

interface SismoEmCache {
  sismo: Sismo;
  atualizadoEm: number;
}

const TENTATIVAS_MAXIMAS = 2;

/** Looks for the event in any feed already cached, so the panel paints at once. */
function procurarNosFeeds(queryClient: QueryClient, id: string): SismoEmCache | undefined {
  for (const [chave, feed] of queryClient.getQueriesData<FeedSismos>({ queryKey: ['feed'] })) {
    const sismo = feed?.sismos.find((item) => item.id === id);
    if (sismo) {
      return { sismo, atualizadoEm: queryClient.getQueryState(chave)?.dataUpdatedAt ?? 0 };
    }
  }
  return undefined;
}

function deveTentarDeNovo(falhas: number, erro: Error): boolean {
  const naoExiste = erro instanceof ErroFeed && erro.status === 404;
  return !naoExiste && falhas < TENTATIVAS_MAXIMAS;
}

export function useEvento(id: string) {
  const queryClient = useQueryClient();
  const emCache = procurarNosFeeds(queryClient, id);

  return useQuery({
    queryKey: ['evento', id],
    // Prefer the URL the feed hands us; build one only for direct deep links.
    queryFn: ({ signal }) => buscarEvento(emCache?.sismo.urlDetalhe ?? urlDetalhePadrao(id), signal),
    initialData: emCache?.sismo,
    initialDataUpdatedAt: emCache?.atualizadoEm,
    staleTime: 60_000,
    retry: deveTentarDeNovo,
  });
}
