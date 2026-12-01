import type { ConfigFlags, Flag } from './tipos'

export type Atribuicoes = Record<string, string>

/**
 * FNV-1a followed by the murmur3 finalizer. FNV alone is fast but its low bits
 * mix poorly for inputs that differ only at the end, which is exactly what
 * `id + flag key` looks like; the finalizer spreads every input bit over the
 * whole word before the modulo.
 */
function hash32(texto: string): number {
  let h = 0x811c9dc5
  for (let i = 0; i < texto.length; i++) {
    h ^= texto.charCodeAt(i)
    h = Math.imul(h, 0x01000193)
  }
  h ^= h >>> 16
  h = Math.imul(h, 0x85ebca6b)
  h ^= h >>> 13
  h = Math.imul(h, 0xc2b2ae35)
  h ^= h >>> 16
  return h >>> 0
}

/**
 * The flag key is part of the input so that landing on the second variant of
 * one experiment says nothing about the others.
 */
export function calcularBalde(idVisitante: string, chaveFlag: string): number {
  return hash32(`${idVisitante}:${chaveFlag}`) % 100
}

export function sortearVariante(flag: Flag, chaveFlag: string, idVisitante: string): string {
  const [padrao, alternativa] = flag.variantes
  if (!flag.ativa) return padrao

  return calcularBalde(idVisitante, chaveFlag) < flag.percentual ? alternativa : padrao
}

export function sortearVariantes(config: ConfigFlags, idVisitante: string): Atribuicoes {
  const atribuicoes: Atribuicoes = {}
  for (const [chave, flag] of Object.entries(config.flags)) {
    atribuicoes[chave] = sortearVariante(flag, chave, idVisitante)
  }
  return atribuicoes
}

/**
 * `?<flag>=<variante>` lets a visitor's explicit choice (or a QA link) win over
 * the draw. Only known variants are honoured, so the query string cannot
 * inject arbitrary values into the page.
 */
export function lerVariantesForcadas(parametros: URLSearchParams, config: ConfigFlags): Atribuicoes {
  const forcadas: Atribuicoes = {}
  for (const [chave, flag] of Object.entries(config.flags)) {
    const pedida = parametros.get(chave)
    if (pedida && flag.variantes.includes(pedida)) forcadas[chave] = pedida
  }
  return forcadas
}
