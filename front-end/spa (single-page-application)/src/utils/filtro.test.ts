import { describe, expect, it } from 'vitest';
import type { Sismo } from '../api/tipos';
import { escreverFiltros, lerFiltros } from '../hooks/useFiltrosUrl';
import { FILTROS_PADRAO, filtrarSismos, filtrosAtivos } from './filtro';

function sismo(id: string, magnitude: number | null, local: string, alerta: Sismo['alerta'] = null): Sismo {
  return {
    id,
    titulo: id,
    magnitude,
    tipoMagnitude: 'ml',
    local,
    horario: 0,
    atualizado: 0,
    longitude: 0,
    latitude: 0,
    profundidadeKm: 10,
    significancia: 0,
    alerta,
    tsunami: false,
    revisado: true,
    sentidoPor: null,
    intensidadePercebida: null,
    intensidadeInstrumental: null,
    rede: null,
    estacoes: null,
    lacunaAzimutal: null,
    urlUsgs: '',
    urlDetalhe: null,
  };
}

const LISTA = [
  sismo('a', 1.2, 'Anchorage, Alaska'),
  sismo('b', 4.8, 'Valparaíso, Chile', 'green'),
  sismo('c', null, 'Somewhere'),
  sismo('d', 6.1, 'Hualien City, Taiwan', 'yellow'),
];

describe('filtrarSismos', () => {
  it('applies the minimum magnitude, excluding unknown magnitudes', () => {
    const ids = filtrarSismos(LISTA, { ...FILTROS_PADRAO, magnitudeMinima: 4 }).map((s) => s.id);
    expect(ids).toEqual(['b', 'd']);
  });

  it('keeps unknown magnitudes only when the minimum is zero', () => {
    expect(filtrarSismos(LISTA, { ...FILTROS_PADRAO, magnitudeMinima: 0 })).toHaveLength(4);
  });

  it('matches place text ignoring case and accents', () => {
    const ids = filtrarSismos(LISTA, { ...FILTROS_PADRAO, magnitudeMinima: 0, busca: 'VALPARAISO' }).map((s) => s.id);
    expect(ids).toEqual(['b']);
  });

  it('can restrict to events with an issued alert', () => {
    const ids = filtrarSismos(LISTA, { ...FILTROS_PADRAO, magnitudeMinima: 0, somenteComAlerta: true }).map((s) => s.id);
    expect(ids).toEqual(['b', 'd']);
  });

  it('reports whether any narrowing filter is active', () => {
    expect(filtrosAtivos(FILTROS_PADRAO)).toBe(false);
    expect(filtrosAtivos({ ...FILTROS_PADRAO, janela: 'semana' })).toBe(false);
    expect(filtrosAtivos({ ...FILTROS_PADRAO, busca: 'chile' })).toBe(true);
  });
});

describe('filters in the query string', () => {
  it('reads defaults from an empty query string', () => {
    expect(lerFiltros(new URLSearchParams())).toEqual(FILTROS_PADRAO);
  });

  it('rejects invalid values instead of trusting the URL', () => {
    const filtros = lerFiltros(new URLSearchParams('mag=abc&janela=ano&alerta=sim'));
    expect(filtros).toEqual(FILTROS_PADRAO);
    expect(lerFiltros(new URLSearchParams('mag=99')).magnitudeMinima).toBe(10);
  });

  it('round-trips filters and omits defaults from the URL', () => {
    const filtros = { magnitudeMinima: 4.5, janela: 'semana' as const, busca: 'chile', somenteComAlerta: true };
    const parametros = escreverFiltros(new URLSearchParams(), filtros);
    expect(parametros.toString()).toBe('mag=4.5&janela=semana&q=chile&alerta=1');
    expect(lerFiltros(parametros)).toEqual(filtros);
    expect(escreverFiltros(new URLSearchParams(), FILTROS_PADRAO).toString()).toBe('');
  });

  it('preserves unrelated parameters', () => {
    const parametros = escreverFiltros(new URLSearchParams('outro=1'), FILTROS_PADRAO);
    expect(parametros.get('outro')).toBe('1');
  });
});
