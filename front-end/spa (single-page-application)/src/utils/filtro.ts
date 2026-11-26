import type { Sismo } from '../api/tipos';
import type { Janela } from '../api/usgs';
import { atingeMagnitude } from './magnitude';

export interface Filtros {
  magnitudeMinima: number;
  janela: Janela;
  busca: string;
  somenteComAlerta: boolean;
}

export const FILTROS_PADRAO: Filtros = {
  magnitudeMinima: 2.5,
  janela: 'dia',
  busca: '',
  somenteComAlerta: false,
};

function normalizarTexto(texto: string): string {
  return texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

/** The time window is resolved by the feed itself; everything else is filtered here. */
export function filtrarSismos(sismos: readonly Sismo[], filtros: Filtros): Sismo[] {
  const termo = normalizarTexto(filtros.busca);

  return sismos.filter(
    (sismo) =>
      atingeMagnitude(sismo.magnitude, filtros.magnitudeMinima) &&
      (!filtros.somenteComAlerta || sismo.alerta !== null) &&
      (termo === '' || normalizarTexto(sismo.local).includes(termo)),
  );
}

export function filtrosAtivos(filtros: Filtros): boolean {
  return (
    filtros.magnitudeMinima !== FILTROS_PADRAO.magnitudeMinima ||
    filtros.busca !== FILTROS_PADRAO.busca ||
    filtros.somenteComAlerta !== FILTROS_PADRAO.somenteComAlerta
  );
}
