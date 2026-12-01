import type { Flag, LinhaResultado } from './tipos'

export type EstadoFlag = 'ativa' | 'experimento' | 'desligada'

export function classificarEstado(flag: Flag): EstadoFlag {
  if (!flag.ativa) return 'desligada'
  const temTrafegoDividido = flag.percentual > 0 && flag.percentual < 100
  return temTrafegoDividido ? 'experimento' : 'ativa'
}

/** Traffic reads "A / B" in percent, in the same order as the variants. */
export function descreverTrafego(flag: Flag): string {
  const estado = classificarEstado(flag)
  if (estado === 'desligada') return '—'
  if (estado === 'ativa') return '100%'
  return `${100 - flag.percentual} / ${flag.percentual}`
}

export function somarExposicoes(resultados: LinhaResultado[], chave: string): number {
  return resultados.filter((linha) => linha.flag === chave).reduce((total, linha) => total + linha.exposicoes, 0)
}

export const formatarNumero = new Intl.NumberFormat('pt-BR').format
