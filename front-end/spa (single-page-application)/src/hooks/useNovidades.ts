import { useEffect, useRef, useState } from 'react';
import type { Sismo } from '../api/tipos';

const DURACAO_DESTAQUE_MS = 4_000;
const NENHUM: ReadonlySet<string> = new Set();

function idsNovos(atuais: ReadonlySet<string>, conhecidos: ReadonlySet<string>): Set<string> {
  return new Set([...atuais].filter((id) => !conhecidos.has(id)));
}

/**
 * Returns the ids that appeared since the previous poll. The first load is
 * not "new": only arrivals while the user is watching are highlighted.
 * `contexto` identifies the list (the time window); changing it resets the baseline.
 */
export function useNovidades(sismos: readonly Sismo[] | undefined, contexto: string) {
  const conhecidos = useRef<ReadonlySet<string> | null>(null);
  const contextoConhecido = useRef(contexto);
  const [novos, definirNovos] = useState<ReadonlySet<string>>(NENHUM);

  useEffect(() => {
    if (!sismos) return;
    const atuais = new Set(sismos.map((sismo) => sismo.id));
    const linhaDeBase = conhecidos.current;
    const mesmoContexto = contextoConhecido.current === contexto;

    conhecidos.current = atuais;
    contextoConhecido.current = contexto;
    if (linhaDeBase === null || !mesmoContexto) return;

    const chegados = idsNovos(atuais, linhaDeBase);
    if (chegados.size === 0) return;

    definirNovos(chegados);
    const temporizador = window.setTimeout(() => definirNovos(NENHUM), DURACAO_DESTAQUE_MS);
    return () => window.clearTimeout(temporizador);
  }, [sismos, contexto]);

  return novos;
}
