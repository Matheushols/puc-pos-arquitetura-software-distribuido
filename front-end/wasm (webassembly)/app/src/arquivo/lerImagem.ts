/** Decodes a local file into a bitmap. The file never leaves the device. */
export function lerImagem(arquivo: File): Promise<ImageBitmap> {
  return createImageBitmap(arquivo);
}
