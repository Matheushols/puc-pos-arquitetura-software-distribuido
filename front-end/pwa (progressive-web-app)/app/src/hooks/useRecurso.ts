import { useCallback, useEffect, useRef, useState } from 'react';

export type EstadoRecurso<T> =
  | { situacao: 'carregando' }
  | { situacao: 'pronto'; dados: T }
  | { situacao: 'erro'; erro: unknown };

interface EstadoInterno<T> {
  chave: string;
  tentativa: number;
  estado: EstadoRecurso<T>;
}

const CARREGANDO = { situacao: 'carregando' } as const;

/*
 * Loads one async resource identified by `chave`. The key, not the loader
 * function, decides when to reload: callers pass inline closures, and keying on
 * them would refetch on every render.
 */
export function useRecurso<T>(
  chave: string,
  carregar: (sinal: AbortSignal) => Promise<T>,
): EstadoRecurso<T> & { tentarDeNovo: () => void } {
  const carregarAtual = useRef(carregar);
  const [tentativa, setTentativa] = useState(0);
  const [interno, setInterno] = useState<EstadoInterno<T> | null>(null);

  useEffect(() => {
    carregarAtual.current = carregar;
  });

  useEffect(() => {
    const controle = new AbortController();
    const concluir = (estado: EstadoRecurso<T>) => setInterno({ chave, tentativa, estado });

    carregarAtual.current(controle.signal).then(
      (dados) => concluir({ situacao: 'pronto', dados }),
      (erro: unknown) => {
        if (controle.signal.aborted) return;
        concluir({ situacao: 'erro', erro });
      },
    );
    return () => controle.abort();
  }, [chave, tentativa]);

  const tentarDeNovo = useCallback(() => setTentativa((atual) => atual + 1), []);
  const estaAtualizado = interno?.chave === chave && interno.tentativa === tentativa;

  return { ...(estaAtualizado ? interno.estado : CARREGANDO), tentarDeNovo };
}
