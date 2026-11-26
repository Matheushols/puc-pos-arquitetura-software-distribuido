import type { Fuso, UnidadeDistancia } from '../utils/formato';

export type Acao =
  | { tipo: 'limiar/definir'; magnitude: number }
  | { tipo: 'fuso/definir'; fuso: Fuso }
  | { tipo: 'unidade/definir'; unidade: UnidadeDistancia }
  | { tipo: 'regiao/alternar'; idRegiao: string }
  | { tipo: 'preferencias/restaurar' };

export const definirLimiar = (magnitude: number): Acao => ({ tipo: 'limiar/definir', magnitude });

export const definirFuso = (fuso: Fuso): Acao => ({ tipo: 'fuso/definir', fuso });

export const definirUnidade = (unidade: UnidadeDistancia): Acao => ({
  tipo: 'unidade/definir',
  unidade,
});

export const alternarRegiao = (idRegiao: string): Acao => ({ tipo: 'regiao/alternar', idRegiao });

export const restaurarPreferencias = (): Acao => ({ tipo: 'preferencias/restaurar' });
