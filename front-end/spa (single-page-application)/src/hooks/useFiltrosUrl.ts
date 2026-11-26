import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router';
import type { Janela } from '../api/usgs';
import { FILTROS_PADRAO, type Filtros } from '../utils/filtro';
import { MAGNITUDE_MAXIMA, MAGNITUDE_MINIMA } from '../utils/magnitude';

const JANELAS: readonly Janela[] = ['hora', 'dia', 'semana'];

function lerMagnitude(valor: string | null): number {
  const numero = valor === null ? NaN : Number(valor);
  if (!Number.isFinite(numero)) return FILTROS_PADRAO.magnitudeMinima;
  return Math.min(Math.max(numero, MAGNITUDE_MINIMA), MAGNITUDE_MAXIMA);
}

function lerJanela(valor: string | null): Janela {
  return JANELAS.find((janela) => janela === valor) ?? FILTROS_PADRAO.janela;
}

export function lerFiltros(parametros: URLSearchParams): Filtros {
  return {
    magnitudeMinima: lerMagnitude(parametros.get('mag')),
    janela: lerJanela(parametros.get('janela')),
    busca: parametros.get('q') ?? FILTROS_PADRAO.busca,
    somenteComAlerta: parametros.get('alerta') === '1',
  };
}

/** Default values are omitted so shared links stay short. */
function definirOuRemover(parametros: URLSearchParams, chave: string, valor: string, padrao: string) {
  if (valor === padrao) parametros.delete(chave);
  else parametros.set(chave, valor);
}

export function escreverFiltros(base: URLSearchParams, filtros: Filtros): URLSearchParams {
  const parametros = new URLSearchParams(base);
  const padrao = FILTROS_PADRAO;
  definirOuRemover(parametros, 'mag', String(filtros.magnitudeMinima), String(padrao.magnitudeMinima));
  definirOuRemover(parametros, 'janela', filtros.janela, padrao.janela);
  definirOuRemover(parametros, 'q', filtros.busca, padrao.busca);
  definirOuRemover(parametros, 'alerta', filtros.somenteComAlerta ? '1' : '', '');
  return parametros;
}

/**
 * Continuous inputs (slider, text) replace the history entry so the back
 * button is not flooded; discrete choices push a new entry.
 */
const CAMPOS_CONTINUOS: ReadonlySet<string> = new Set<keyof Filtros>(['magnitudeMinima', 'busca']);

function mudancaContinua(mudanca: Partial<Filtros>): boolean {
  return Object.keys(mudanca).every((campo) => CAMPOS_CONTINUOS.has(campo));
}

export function useFiltrosUrl() {
  const [parametros, definirParametros] = useSearchParams();
  const filtros = useMemo(() => lerFiltros(parametros), [parametros]);

  const atualizar = useCallback(
    (mudanca: Partial<Filtros>) => {
      definirParametros(
        (atuais) => escreverFiltros(atuais, { ...lerFiltros(atuais), ...mudanca }),
        { replace: mudancaContinua(mudanca) },
      );
    },
    [definirParametros],
  );

  /** Clears the narrowing filters but keeps the chosen time window. */
  const limpar = useCallback(() => {
    definirParametros((atuais) =>
      escreverFiltros(atuais, { ...FILTROS_PADRAO, janela: lerFiltros(atuais).janela }),
    );
  }, [definirParametros]);

  return { filtros, atualizar, limpar };
}
