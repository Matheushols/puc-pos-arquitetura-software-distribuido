/*
 * Synthetic test image for the battery. Smooth colour fields plus a little
 * noise, close enough to a photograph that k-means converges in a realistic
 * number of iterations, and fully deterministic so every run, engine and
 * machine works on the same pixels. The user's own image is never used.
 */
export function gerarImagemTeste(largura: number, altura: number): Uint8ClampedArray<ArrayBuffer> {
  const pixels = new Uint8ClampedArray(largura * altura * 4);
  let ruido = 0x2545f491;
  for (let y = 0; y < altura; y++) {
    for (let x = 0; x < largura; x++) {
      ruido = (Math.imul(ruido, 1_664_525) + 1_013_904_223) >>> 0;
      const variacao = (ruido >>> 27) - 16;
      const i = (y * largura + x) * 4;
      pixels[i] = 128 + 90 * Math.sin(x / 211 + y / 389) + variacao;
      pixels[i + 1] = 128 + 90 * Math.sin(x / 293 - y / 157 + 1.7) + variacao;
      pixels[i + 2] = 128 + 90 * Math.cos((x + y) / 347) + variacao;
      pixels[i + 3] = 255;
    }
  }
  return pixels;
}
