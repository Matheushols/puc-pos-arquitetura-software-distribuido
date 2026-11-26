export type FaixaMagnitude = 'baixa' | 'media' | 'alta' | 'severa';

interface DefinicaoFaixa {
  faixa: FaixaMagnitude;
  minimo: number;
  rotulo: string;
}

/** Ordered from strongest to weakest so the first match wins. */
const FAIXAS: readonly DefinicaoFaixa[] = [
  { faixa: 'severa', minimo: 6, rotulo: 'severa' },
  { faixa: 'alta', minimo: 4, rotulo: 'alta' },
  { faixa: 'media', minimo: 2.5, rotulo: 'moderada' },
  { faixa: 'baixa', minimo: -Infinity, rotulo: 'baixa' },
];

const COR_POR_FAIXA: Record<FaixaMagnitude, string> = {
  baixa: '#6E8A99',
  media: '#E0B84C',
  alta: '#E07A3C',
  severa: '#D1453B',
};

export const MAGNITUDE_MINIMA = 0;
export const MAGNITUDE_MAXIMA = 10;

function definicaoDe(magnitude: number | null): DefinicaoFaixa {
  const valor = magnitude ?? -Infinity;
  return FAIXAS.find((definicao) => valor >= definicao.minimo) ?? FAIXAS[FAIXAS.length - 1]!;
}

export function faixaDe(magnitude: number | null): FaixaMagnitude {
  return definicaoDe(magnitude).faixa;
}

export function rotuloFaixa(magnitude: number | null): string {
  return definicaoDe(magnitude).rotulo;
}

/** Hex value, for consumers that cannot read CSS variables (map and charts). */
export function corDe(magnitude: number | null): string {
  return COR_POR_FAIXA[faixaDe(magnitude)];
}

export function formatarMagnitude(magnitude: number | null): string {
  return magnitude === null ? '—' : magnitude.toFixed(1);
}

/** Marker radius grows with magnitude so color is never the only cue. */
export function raioMarcador(magnitude: number | null): number {
  const valor = Math.max(magnitude ?? 0, 0);
  return 3 + valor * 2.2;
}

/** Null magnitudes never pass a minimum-magnitude filter above zero. */
export function atingeMagnitude(magnitude: number | null, minimo: number): boolean {
  if (magnitude === null) return minimo <= MAGNITUDE_MINIMA;
  return magnitude >= minimo;
}
