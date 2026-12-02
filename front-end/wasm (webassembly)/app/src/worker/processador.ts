/*
 * Runs every operation off the main thread. A blur over twelve megapixels
 * takes long enough to freeze the page, and a frozen page is worse than a
 * slow one: here the progress bar keeps moving and the cancel button keeps
 * answering. This holds for both implementations; it is architecture
 * hygiene, not a WebAssembly advantage.
 *
 * The open image lives inside the WebAssembly module's linear memory for its
 * whole life in the editor. Both implementations work on that same buffer,
 * so applying several filters in a row never copies pixels across the
 * boundary again.
 */
import { expose, transfer } from 'comlink';
import { converterEmCinza } from '../operacoes/cinza';
import { desfocar } from '../operacoes/desfocar';
import { extrairPaleta } from '../operacoes/extrairPaleta';
import { montarPaleta } from '../operacoes/montarPaleta';
import type { Motor, Operacao, Parametros, ResultadoOperacao } from '../tipos';
import { carregarModulo, ImagemNoModulo } from './ponte';

let imagem: ImagemNoModulo | null = null;

function exigirImagem(): ImagemNoModulo {
  if (!imagem) throw new Error('Nenhuma imagem carregada no processador.');
  return imagem;
}

const processador = {
  /** Places the transferred pixels in linear memory: the one crossing per image. */
  async carregar(pixels: Uint8ClampedArray, largura: number, altura: number): Promise<void> {
    await carregarModulo();
    imagem?.liberar();
    imagem = null;
    const nova = new ImagemNoModulo(largura, altura);
    nova.escrever(pixels);
    imagem = nova;
  },

  aplicar(operacao: Operacao, motor: Motor, parametros: Parametros): ResultadoOperacao {
    const atual = exigirImagem();
    // The clock wraps the computation alone: no message passing, no copy.
    const inicio = performance.now();
    const paletaBruta =
      motor === 'webassembly'
        ? executarNoModulo(operacao, atual, parametros)
        : executarEmTypeScript(operacao, atual, parametros);
    const tempoMs = performance.now() - inicio;

    // The palette leaves the image untouched: no pixels need to go back.
    if (paletaBruta) return { tempoMs, paleta: montarPaleta(paletaBruta) };

    // Linear memory cannot be transferred, so the result shown on screen is
    // one copy out of it, then moved to the main thread without cloning.
    const pixels = atual.pixels().slice();
    return transfer({ tempoMs, pixels }, [pixels.buffer]);
  },
};

/**
 * TypeScript works on a view over the same linear memory: no copy either.
 * Returns the raw palette when the operation extracts one.
 */
function executarEmTypeScript(operacao: Operacao, alvo: ImagemNoModulo, parametros: Parametros): Uint32Array | null {
  switch (operacao) {
    case 'cinza':
      converterEmCinza(alvo.pixels());
      return null;
    case 'desfoque':
      desfocar(alvo.pixels(), alvo.largura, alvo.altura, parametros.raio);
      return null;
    case 'paleta':
      return extrairPaleta(alvo.pixels(), parametros.cores);
  }
}

function executarNoModulo(operacao: Operacao, alvo: ImagemNoModulo, parametros: Parametros): Uint32Array | null {
  switch (operacao) {
    case 'cinza':
      alvo.aplicarCinza();
      return null;
    case 'desfoque':
      alvo.aplicarDesfoque(parametros.raio);
      return null;
    case 'paleta':
      return alvo.extrairPaleta(parametros.cores);
  }
}

export type Processador = typeof processador;

expose(processador);
