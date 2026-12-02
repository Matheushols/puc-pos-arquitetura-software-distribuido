/*
 * Runs every operation off the main thread. A blur over twelve megapixels
 * takes long enough to freeze the page, and a frozen page is worse than a
 * slow one: here the progress bar keeps moving and the cancel button keeps
 * answering. This holds for both implementations; it is architecture
 * hygiene, not a WebAssembly advantage.
 */
import { expose, transfer } from 'comlink';
import { converterEmCinza } from '../operacoes/cinza';
import type { Operacao } from '../tipos';

interface ImagemCarregada {
  pixels: Uint8ClampedArray;
  largura: number;
  altura: number;
}

let imagem: ImagemCarregada | null = null;

function exigirImagem(): ImagemCarregada {
  if (!imagem) throw new Error('Nenhuma imagem carregada no processador.');
  return imagem;
}

const processador = {
  /** Takes ownership of the transferred pixels; the caller's copy is detached. */
  carregar(pixels: Uint8ClampedArray, largura: number, altura: number): void {
    imagem = { pixels, largura, altura };
  },

  aplicar(operacao: Operacao): Uint8ClampedArray<ArrayBuffer> {
    const { pixels } = exigirImagem();
    switch (operacao) {
      case 'cinza':
        converterEmCinza(pixels);
        break;
    }
    // The worker keeps its own pixels for the next operation, so the result
    // sent back is a copy that is then transferred, not cloned again.
    const resultado = pixels.slice();
    return transfer(resultado, [resultado.buffer]);
  },
};

export type Processador = typeof processador;

expose(processador);
