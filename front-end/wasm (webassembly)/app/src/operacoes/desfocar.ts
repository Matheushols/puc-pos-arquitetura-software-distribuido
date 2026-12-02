/*
 * Separable Gaussian blur, twin of nucleo/src/desfocar.rs.
 *
 * A horizontal pass writes into a temporary buffer and a vertical pass writes
 * back, so each pixel reads 2 * raio + 1 neighbours per pass. Edges are
 * handled by clamping coordinates. Alpha is left untouched. JavaScript
 * numbers are f64, and the Rust side accumulates in f64 too, so the results
 * match.
 */

export const RAIO_MAXIMO = 64;

/** Normalised weights for offsets -raio..raio, with sigma = raio / 3. */
export function montarNucleo(raio: number): Float64Array {
  const sigma = Math.max(raio / 3, 0.5);
  const denominador = 2 * sigma * sigma;
  const pesos = new Float64Array(2 * raio + 1);
  let soma = 0;
  for (let deslocamento = -raio; deslocamento <= raio; deslocamento++) {
    const peso = Math.exp(-(deslocamento * deslocamento) / denominador);
    pesos[deslocamento + raio] = peso;
    soma += peso;
  }
  for (let i = 0; i < pesos.length; i++) pesos[i]! /= soma;
  return pesos;
}

/** Blurs RGBA pixels in place. Allocates one temporary buffer per call, outside the loops. */
export function desfocar(pixels: Uint8ClampedArray, largura: number, altura: number, raio: number): void {
  if (raio <= 0 || largura === 0 || altura === 0) return;
  const pesos = montarNucleo(Math.min(raio, RAIO_MAXIMO));
  const temporario = new Uint8ClampedArray(pixels.length);
  passarNaHorizontal(pixels, temporario, largura, altura, pesos);
  passarNaVertical(temporario, pixels, largura, altura, pesos);
}

function passarNaHorizontal(
  origem: Uint8ClampedArray,
  destino: Uint8ClampedArray,
  largura: number,
  altura: number,
  pesos: Float64Array,
): void {
  const raio = (pesos.length - 1) / 2;
  const ultimaColuna = largura - 1;
  for (let y = 0; y < altura; y++) {
    const linha = y * largura;
    for (let x = 0; x < largura; x++) {
      let vermelho = 0;
      let verde = 0;
      let azul = 0;
      for (let indice = 0; indice < pesos.length; indice++) {
        const vizinho = Math.min(Math.max(x + indice - raio, 0), ultimaColuna);
        const i = (linha + vizinho) * 4;
        const peso = pesos[indice]!;
        vermelho += peso * origem[i]!;
        verde += peso * origem[i + 1]!;
        azul += peso * origem[i + 2]!;
      }
      escreverRgb(destino, (linha + x) * 4, vermelho, verde, azul);
    }
  }
}

function passarNaVertical(
  origem: Uint8ClampedArray,
  destino: Uint8ClampedArray,
  largura: number,
  altura: number,
  pesos: Float64Array,
): void {
  const raio = (pesos.length - 1) / 2;
  const ultimaLinha = altura - 1;
  for (let y = 0; y < altura; y++) {
    for (let x = 0; x < largura; x++) {
      let vermelho = 0;
      let verde = 0;
      let azul = 0;
      for (let indice = 0; indice < pesos.length; indice++) {
        const vizinho = Math.min(Math.max(y + indice - raio, 0), ultimaLinha);
        const i = (vizinho * largura + x) * 4;
        const peso = pesos[indice]!;
        vermelho += peso * origem[i]!;
        verde += peso * origem[i + 1]!;
        azul += peso * origem[i + 2]!;
      }
      escreverRgb(destino, (y * largura + x) * 4, vermelho, verde, azul);
    }
  }
}

/** Math.round matches Rust's round for non-negative values; the array clamps like `as u8`. */
function escreverRgb(destino: Uint8ClampedArray, i: number, vermelho: number, verde: number, azul: number): void {
  destino[i] = Math.round(vermelho);
  destino[i + 1] = Math.round(verde);
  destino[i + 2] = Math.round(azul);
}
