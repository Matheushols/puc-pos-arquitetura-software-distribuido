import type { Sismo } from '../../api/tipos';
import type { Janela } from '../../api/usgs';

const MINUTO = 60_000;
const HORA = 60 * MINUTO;

const BALDE_POR_JANELA: Record<Janela, { tamanhoMs: number; quantidade: number }> = {
  hora: { tamanhoMs: 5 * MINUTO, quantidade: 12 },
  dia: { tamanhoMs: HORA, quantidade: 24 },
  semana: { tamanhoMs: 6 * HORA, quantidade: 28 },
};

export interface Balde {
  inicio: number;
  fim: number;
  total: number;
  maiorMagnitude: number | null;
}

function maior(atual: number | null, candidato: number | null): number | null {
  if (candidato === null) return atual;
  return atual === null ? candidato : Math.max(atual, candidato);
}

/** Groups events into fixed time buckets that end at the current bucket. */
export function agruparPorTempo(sismos: readonly Sismo[], janela: Janela, agora: number): Balde[] {
  const { tamanhoMs, quantidade } = BALDE_POR_JANELA[janela];
  const fimUltimo = Math.ceil(agora / tamanhoMs) * tamanhoMs;
  const inicioPrimeiro = fimUltimo - tamanhoMs * quantidade;

  const baldes: Balde[] = Array.from({ length: quantidade }, (_, indice) => ({
    inicio: inicioPrimeiro + indice * tamanhoMs,
    fim: inicioPrimeiro + (indice + 1) * tamanhoMs,
    total: 0,
    maiorMagnitude: null,
  }));

  for (const sismo of sismos) {
    const balde = baldes[Math.floor((sismo.horario - inicioPrimeiro) / tamanhoMs)];
    if (!balde) continue;
    balde.total += 1;
    balde.maiorMagnitude = maior(balde.maiorMagnitude, sismo.magnitude);
  }
  return baldes;
}
