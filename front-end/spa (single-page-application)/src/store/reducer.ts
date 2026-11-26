import type { Fuso, UnidadeDistancia } from '../utils/formato';
import { MAGNITUDE_MAXIMA, MAGNITUDE_MINIMA } from '../utils/magnitude';
import { regiaoPorId } from '../utils/geo';
import type { Acao } from './acoes';

/**
 * State that genuinely belongs to the user. Server data lives in TanStack
 * Query and view state lives in the URL; neither belongs here.
 */
export interface Preferencias {
  /** Events at or above this magnitude, inside a monitored region, raise an alert. */
  limiarAlerta: number;
  fuso: Fuso;
  unidade: UnidadeDistancia;
  regioesMonitoradas: string[];
}

export const PREFERENCIAS_PADRAO: Preferencias = {
  limiarAlerta: 4.5,
  fuso: 'local',
  unidade: 'km',
  regioesMonitoradas: ['america-sul'],
};

function limitarMagnitude(valor: number): number {
  return Math.min(Math.max(valor, MAGNITUDE_MINIMA), MAGNITUDE_MAXIMA);
}

function alternarItem(lista: readonly string[], item: string): string[] {
  return lista.includes(item) ? lista.filter((atual) => atual !== item) : [...lista, item];
}

export function reducerPreferencias(estado: Preferencias, acao: Acao): Preferencias {
  switch (acao.tipo) {
    case 'limiar/definir':
      return { ...estado, limiarAlerta: limitarMagnitude(acao.magnitude) };
    case 'fuso/definir':
      return { ...estado, fuso: acao.fuso };
    case 'unidade/definir':
      return { ...estado, unidade: acao.unidade };
    case 'regiao/alternar':
      if (!regiaoPorId(acao.idRegiao)) return estado;
      return {
        ...estado,
        regioesMonitoradas: alternarItem(estado.regioesMonitoradas, acao.idRegiao),
      };
    case 'preferencias/restaurar':
      return PREFERENCIAS_PADRAO;
  }
}
