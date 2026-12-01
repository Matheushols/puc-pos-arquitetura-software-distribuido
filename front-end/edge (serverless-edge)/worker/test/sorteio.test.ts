import { describe, expect, it } from 'vitest'
import { calcularBalde, lerVariantesForcadas, sortearVariante } from '../src/sorteio'
import type { Flag } from '../src/tipos'

function criarFlag(parcial: Partial<Flag> = {}): Flag {
  return {
    ativa: true,
    percentual: 50,
    variantes: ['a', 'b'],
    descricao: '',
    ...parcial,
  }
}

function gerarIds(quantidade: number): string[] {
  return Array.from({ length: quantidade }, () => crypto.randomUUID())
}

describe('calcularBalde', () => {
  it('devolve sempre o mesmo numero para o mesmo par', () => {
    const id = crypto.randomUUID()
    const baldes = Array.from({ length: 10 }, () => calcularBalde(id, 'cta-texto'))
    expect(new Set(baldes).size).toBe(1)
  })

  it('fica entre 0 e 99', () => {
    for (const id of gerarIds(2_000)) {
      const balde = calcularBalde(id, 'cta-texto')
      expect(balde).toBeGreaterThanOrEqual(0)
      expect(balde).toBeLessThan(100)
    }
  })
})

describe('sortearVariante', () => {
  it('entrega a variante padrao quando a flag esta desligada', () => {
    const flag = criarFlag({ ativa: false, percentual: 100 })
    for (const id of gerarIds(200)) expect(sortearVariante(flag, 'x', id)).toBe('a')
  })

  it('respeita os extremos de 0% e 100%', () => {
    for (const id of gerarIds(200)) {
      expect(sortearVariante(criarFlag({ percentual: 0 }), 'x', id)).toBe('a')
      expect(sortearVariante(criarFlag({ percentual: 100 }), 'x', id)).toBe('b')
    }
  })

  it('divide o trafego na proporcao configurada', () => {
    const ids = gerarIds(20_000)
    const flag = criarFlag({ percentual: 30 })
    const naAlternativa = ids.filter((id) => sortearVariante(flag, 'ciclo-padrao', id) === 'b').length
    expect(naAlternativa / ids.length).toBeCloseTo(0.3, 1)
  })

  it('nao correlaciona experimentos diferentes', () => {
    const ids = gerarIds(20_000)
    const flag = criarFlag({ percentual: 50 })
    const nasDuas = ids.filter(
      (id) => sortearVariante(flag, 'destaque-plano', id) === 'b' && sortearVariante(flag, 'cta-texto', id) === 'b',
    ).length
    // Independent experiments put a quarter of visitors in both B variants.
    expect(nasDuas / ids.length).toBeCloseTo(0.25, 1)
  })
})

describe('lerVariantesForcadas', () => {
  const config = {
    versao: 1,
    atualizadoEm: '',
    flags: { 'ciclo-padrao': criarFlag({ variantes: ['mensal', 'anual'] }) },
  }

  it('aceita uma variante conhecida', () => {
    const parametros = new URLSearchParams('ciclo-padrao=mensal')
    expect(lerVariantesForcadas(parametros, config)).toEqual({ 'ciclo-padrao': 'mensal' })
  })

  it('ignora valores que nao sao variantes da flag', () => {
    const parametros = new URLSearchParams('ciclo-padrao=<script>&outra=x')
    expect(lerVariantesForcadas(parametros, config)).toEqual({})
  })
})
