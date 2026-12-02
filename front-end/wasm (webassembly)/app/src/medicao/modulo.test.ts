import { describe, expect, it } from 'vitest';
import { calcularOperacoesParaPagar, calcularTempoDownloadMs } from './modulo';

describe('custo do modulo', () => {
  it('converte bytes em tempo de download na banda dada', () => {
    expect(calcularTempoDownloadMs(1_250_000, 10)).toBe(1000);
  });

  it('arredonda para cima a quantidade de operacoes', () => {
    expect(calcularOperacoesParaPagar(100, 30)).toBe(4);
  });

  it('paga na primeira operacao quando a economia ja cobre o download', () => {
    expect(calcularOperacoesParaPagar(10, 500)).toBe(1);
  });

  it('nunca paga quando o webassembly nao economiza', () => {
    expect(calcularOperacoesParaPagar(10, -2)).toBeNull();
  });
});
