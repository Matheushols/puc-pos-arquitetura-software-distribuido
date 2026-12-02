import { describe, expect, it } from 'vitest';
import { calcularMediana, CASOS_DE_TESTE, descartarAquecimento, resumirAmostras, TAMANHOS_DE_TESTE } from './executor';

describe('calcularMediana', () => {
  it('pega o valor do meio numa quantidade impar', () => {
    expect(calcularMediana([9, 1, 5, 3, 7])).toBe(5);
  });

  it('faz a media dos dois do meio numa quantidade par', () => {
    expect(calcularMediana([4, 1, 3, 2])).toBe(2.5);
  });

  it('ignora um valor extremo, ao contrario da media', () => {
    expect(calcularMediana([10, 11, 10, 12, 500])).toBe(11);
  });
});

describe('resumirAmostras', () => {
  it('descarta a primeira execucao, que paga o aquecimento', () => {
    expect(descartarAquecimento([100, 1, 2])).toEqual([1, 2]);

    const amostras = [1000, 10, 12, 11, 13, 9].map((totalMs) => ({ totalMs, calculoMs: totalMs, travessiaMs: 0 }));
    const resultado = resumirAmostras(CASOS_DE_TESTE[0]!, TAMANHOS_DE_TESTE[0]!, 'typescript', amostras);
    expect(resultado.amostrasMs).toEqual([10, 12, 11, 13, 9]);
    expect(resultado.medianaMs).toBe(11);
  });
});
