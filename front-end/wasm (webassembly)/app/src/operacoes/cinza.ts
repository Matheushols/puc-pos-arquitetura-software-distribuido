/*
 * BT.601 luma in 8-bit fixed point: the weights 77, 150 and 29 add up to 256,
 * so the shift by 8 replaces a division and 128 rounds to nearest. One
 * multiply-add per channel and per pixel: the cheapest operation in the
 * project, kept on purpose as the case where crossing into WebAssembly does
 * not pay off. nucleo/src/cinza.rs implements exactly the same arithmetic.
 *
 * Works in place on RGBA pixels; alpha is left untouched.
 */
export function converterEmCinza(pixels: Uint8ClampedArray): void {
  for (let i = 0; i < pixels.length; i += 4) {
    const luma = (77 * pixels[i]! + 150 * pixels[i + 1]! + 29 * pixels[i + 2]! + 128) >> 8;
    pixels[i] = luma;
    pixels[i + 1] = luma;
    pixels[i + 2] = luma;
  }
}
