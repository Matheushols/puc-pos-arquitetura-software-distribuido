/** Decodes a local file into a bitmap. The file never leaves the device. */
export function lerImagem(arquivo: File): Promise<ImageBitmap> {
  return createImageBitmap(arquivo);
}

export function calcularMegapixels(largura: number, altura: number): number {
  return (largura * altura) / 1_000_000;
}
