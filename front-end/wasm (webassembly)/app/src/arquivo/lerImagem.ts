import { formatarMegapixels } from '../medicao/formato';

/**
 * Above this the editor refuses the image instead of risking the tab: the
 * pixels, a canvas copy and the blur's temporary buffer each take
 * 4 bytes per pixel, and the module's 32-bit memory tops out at 4 GB.
 */
export const LIMITE_MEGAPIXELS = 50;

/** A failure the user can act on, with a message meant to be shown as is. */
export class ErroImagem extends Error {
  constructor(mensagem: string) {
    super(mensagem);
    this.name = 'ErroImagem';
  }
}

/** Decodes a local file into a bitmap. The file never leaves the device. */
export async function lerImagem(arquivo: File): Promise<ImageBitmap> {
  let bitmap: ImageBitmap;
  try {
    bitmap = await createImageBitmap(arquivo);
  } catch {
    throw new ErroImagem(`Não foi possível abrir “${arquivo.name}” como imagem.`);
  }
  verificarTamanho(bitmap);
  return bitmap;
}

function verificarTamanho(bitmap: ImageBitmap): void {
  const megapixels = (bitmap.width * bitmap.height) / 1_000_000;
  if (megapixels <= LIMITE_MEGAPIXELS) return;
  bitmap.close();
  throw new ErroImagem(
    `A imagem tem ${formatarMegapixels(megapixels)}, acima do limite de ${LIMITE_MEGAPIXELS} MP. Reduza a resolução e tente de novo.`,
  );
}
