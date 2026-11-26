import { describe, expect, it } from 'vitest';
import type { Sismo } from '../api/tipos';
import { agruparPorTempo } from '../componentes/Histograma/agrupamento';
import { contarFalhasConsecutivas, intervaloComRecuo } from '../hooks/useSismos';
import { formatarCoordenadas, formatarProfundidade, formatarRelativo } from './formato';
import { contemPonto, estaEmAlgumaRegiao } from './geo';
import { atingeMagnitude, faixaDe, formatarMagnitude } from './magnitude';

describe('magnitude', () => {
  it('classifies the four bands at their boundaries', () => {
    expect(faixaDe(2.4)).toBe('baixa');
    expect(faixaDe(2.5)).toBe('media');
    expect(faixaDe(4)).toBe('alta');
    expect(faixaDe(6)).toBe('severa');
    expect(faixaDe(null)).toBe('baixa');
  });

  it('formats null magnitudes without crashing', () => {
    expect(formatarMagnitude(null)).toBe('—');
    expect(formatarMagnitude(4.25)).toBe('4.3');
  });

  it('compares null magnitudes safely', () => {
    expect(atingeMagnitude(null, 2.5)).toBe(false);
    expect(atingeMagnitude(3, 2.5)).toBe(true);
  });
});

describe('formato', () => {
  it('describes elapsed time in the largest sensible unit', () => {
    const agora = 10 * 24 * 3_600_000;
    expect(formatarRelativo(agora - 14_000, agora)).toBe('há 14 s');
    expect(formatarRelativo(agora - 6 * 60_000, agora)).toBe('há 6 min');
    expect(formatarRelativo(agora - 3 * 3_600_000, agora)).toBe('há 3 h');
    expect(formatarRelativo(agora - 2 * 86_400_000, agora)).toBe('há 2 d');
  });

  it('converts depth to miles when asked', () => {
    expect(formatarProfundidade(10, 'km')).toBe('10 km');
    expect(formatarProfundidade(16.09344, 'mi')).toBe('10 mi');
  });

  it('labels hemispheres in Portuguese', () => {
    expect(formatarCoordenadas(-35.9, 178.26)).toBe('35.900° S, 178.260° L');
    expect(formatarCoordenadas(34.1, -117.9)).toBe('34.100° N, 117.900° O');
  });
});

describe('geo', () => {
  it('checks a point against a regular box', () => {
    expect(contemPonto([-82, -56, -34, 13], -70, -33)).toBe(true);
    expect(contemPonto([-82, -56, -34, 13], 10, -33)).toBe(false);
  });

  it('handles boxes crossing the antimeridian', () => {
    expect(contemPonto([170, -50, -170, -30], 178, -40)).toBe(true);
    expect(contemPonto([170, -50, -170, -30], -175, -40)).toBe(true);
    expect(contemPonto([170, -50, -170, -30], 0, -40)).toBe(false);
  });

  it('finds whether a point lies in any monitored region', () => {
    expect(estaEmAlgumaRegiao(['japao'], 140, 36)).toBe(true);
    expect(estaEmAlgumaRegiao(['japao', 'inexistente'], -70, -33)).toBe(false);
  });
});

describe('polling backoff', () => {
  it('doubles the interval per failed cycle, up to eight minutes', () => {
    expect([0, 1, 2, 3, 7].map(intervaloComRecuo)).toEqual([60_000, 120_000, 240_000, 480_000, 480_000]);
  });

  it('counts failures since the last success', () => {
    const consulta = {};
    expect(contarFalhasConsecutivas(consulta, { errorUpdateCount: 0, dataUpdatedAt: 10, errorUpdatedAt: 0 })).toBe(0);
    expect(contarFalhasConsecutivas(consulta, { errorUpdateCount: 2, dataUpdatedAt: 10, errorUpdatedAt: 30 })).toBe(2);
    // A success resets the count, even though errorUpdateCount never decreases.
    expect(contarFalhasConsecutivas(consulta, { errorUpdateCount: 2, dataUpdatedAt: 40, errorUpdatedAt: 30 })).toBe(0);
    expect(contarFalhasConsecutivas(consulta, { errorUpdateCount: 3, dataUpdatedAt: 40, errorUpdatedAt: 50 })).toBe(1);
  });
});

describe('agruparPorTempo', () => {
  const HORA = 3_600_000;
  const agora = 100 * HORA;
  const em = (horario: number, magnitude: number | null) => ({ horario, magnitude }) as Sismo;

  it('creates one bucket per hour for the day window', () => {
    const baldes = agruparPorTempo([], 'dia', agora);
    expect(baldes).toHaveLength(24);
    expect(baldes.at(-1)?.fim).toBe(agora);
  });

  it('counts events and keeps the largest magnitude per bucket', () => {
    const baldes = agruparPorTempo([em(agora - HORA / 2, 2), em(agora - HORA / 3, 4.1), em(agora - 30 * HORA, 9)], 'dia', agora);
    expect(baldes.at(-1)).toMatchObject({ total: 2, maiorMagnitude: 4.1 });
    expect(baldes.reduce((soma, balde) => soma + balde.total, 0)).toBe(2);
  });
});
