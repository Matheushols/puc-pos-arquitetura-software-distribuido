import type { CorDominante } from '../tipos';

/**
 * Turns the raw `[r, g, b, count]` layout both implementations return into
 * colours sorted by share, most common first. Empty groups are dropped.
 */
export function montarPaleta(bruta: Uint32Array): CorDominante[] {
  let total = 0;
  for (let i = 3; i < bruta.length; i += 4) total += bruta[i]!;
  if (total === 0) return [];

  const cores: CorDominante[] = [];
  for (let i = 0; i < bruta.length; i += 4) {
    const contagem = bruta[i + 3]!;
    if (contagem === 0) continue;
    cores.push({ vermelho: bruta[i]!, verde: bruta[i + 1]!, azul: bruta[i + 2]!, proporcao: contagem / total });
  }
  return cores.sort((a, b) => b.proporcao - a.proporcao);
}

export function formatarHexadecimal({ vermelho, verde, azul }: CorDominante): string {
  return `#${[vermelho, verde, azul].map((canal) => canal.toString(16).padStart(2, '0')).join('')}`.toUpperCase();
}
