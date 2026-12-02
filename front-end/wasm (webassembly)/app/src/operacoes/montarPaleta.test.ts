import { describe, expect, it } from 'vitest';
import { formatarHexadecimal, montarPaleta } from './montarPaleta';

describe('montarPaleta', () => {
  it('ordena pela proporcao e descarta grupos vazios', () => {
    const paleta = montarPaleta(new Uint32Array([10, 20, 30, 1, 0, 0, 0, 0, 255, 255, 255, 3]));
    expect(paleta).toEqual([
      { vermelho: 255, verde: 255, azul: 255, proporcao: 0.75 },
      { vermelho: 10, verde: 20, azul: 30, proporcao: 0.25 },
    ]);
  });

  it('formata em hexadecimal maiusculo', () => {
    expect(formatarHexadecimal({ vermelho: 10, verde: 171, azul: 255, proporcao: 1 })).toBe('#0AABFF');
  });
});
