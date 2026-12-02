import type { Operacao, Parametros } from '../tipos';
import { converterEmCinza } from './cinza';
import { desfocar } from './desfocar';
import { extrairPaleta } from './extrairPaleta';

/**
 * Runs the TypeScript implementation of an operation on RGBA pixels, in
 * place. Returns the raw palette when the operation extracts one instead of
 * changing the image. Used by the worker and by the main-thread demo.
 */
export function executarEmTypeScript(
  operacao: Operacao,
  pixels: Uint8ClampedArray,
  largura: number,
  altura: number,
  parametros: Parametros,
): Uint32Array | null {
  switch (operacao) {
    case 'cinza':
      converterEmCinza(pixels);
      return null;
    case 'desfoque':
      desfocar(pixels, largura, altura, parametros.raio);
      return null;
    case 'paleta':
      return extrairPaleta(pixels, parametros.cores);
  }
}
