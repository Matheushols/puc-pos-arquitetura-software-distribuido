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
import { gerarImagemTeste } from '../medicao/imagemTeste';
import { medirModulo, type TamanhoModulo } from '../medicao/modulo';
import { amostrarServidor } from '../medicao/servidor';
import type { Amostra, Caminho } from '../medicao/tipos';
import { montarPaleta } from '../operacoes/montarPaleta';
import type { Motor, Operacao, Parametros, ResultadoOperacao } from '../tipos';
import { carregarModulo, enderecoModulo, ImagemNoModulo } from './ponte';

let imagem: ImagemNoModulo | null = null;

/** Loads run one after another, and operations wait for the latest one. */
let carregamentoPendente: Promise<void> = Promise.resolve();

/** The battery's synthetic image, kept apart from the one being edited. */
interface ImagemDeTeste {
  original: Uint8ClampedArray<ArrayBuffer>;
  /** Scratch copy reset before each TypeScript run; also receives results read back from the module. */
  trabalho: Uint8ClampedArray;
  noModulo: ImagemNoModulo;
}

let teste: ImagemDeTeste | null = null;

function exigirTeste(): ImagemDeTeste {
  if (!teste) throw new Error('Nenhuma imagem de teste preparada.');
  return teste;
}

function exigirImagem(): ImagemNoModulo {
  if (!imagem) throw new Error('Nenhuma imagem carregada no processador.');
  return imagem;
}

const processador = {
  /** Places the transferred pixels in linear memory: the one crossing per image. */
  carregar(pixels: Uint8ClampedArray, largura: number, altura: number): Promise<void> {
    carregamentoPendente = carregamentoPendente
      .catch(() => undefined)
      .then(async () => {
        await carregarModulo();
        imagem?.liberar();
        imagem = null;
        const nova = new ImagemNoModulo(largura, altura);
        nova.escrever(pixels);
        imagem = nova;
      });
    return carregamentoPendente;
  },

  async aplicar(operacao: Operacao, motor: Motor, parametros: Parametros): Promise<ResultadoOperacao> {
    // Right after a cancel the fresh worker may still be loading the image.
    await carregamentoPendente;
    const atual = exigirImagem();
    // The clock wraps the computation alone: no message passing, no copy.
    const inicio = performance.now();
    const paletaBruta =
      motor === 'webassembly'
        ? executarNoModulo(operacao, atual, parametros)
        : executarEmTypeScript(operacao, atual.pixels(), atual.largura, atual.altura, parametros);
    const tempoMs = performance.now() - inicio;

    // The palette leaves the image untouched: no pixels need to go back.
    if (paletaBruta) return { tempoMs, paleta: montarPaleta(paletaBruta) };

    // Linear memory cannot be transferred, so the result shown on screen is
    // one copy out of it, then moved to the main thread without cloning.
    const pixels = atual.pixels().slice();
    return transfer({ tempoMs, pixels }, [pixels.buffer]);
  },

  /** Size of the .wasm this worker downloaded: raw, gzip and actually transferred. */
  async medirModulo(): Promise<TamanhoModulo> {
    await carregarModulo();
    return medirModulo(enderecoModulo);
  },

  async prepararImagemTeste(largura: number, altura: number): Promise<void> {
    await carregarModulo();
    teste?.noModulo.liberar();
    teste = null;
    const original = gerarImagemTeste(largura, altura);
    teste = { original, trabalho: new Uint8ClampedArray(original.length), noModulo: new ImagemNoModulo(largura, altura) };
  },

  /**
   * One timed run of the battery.
   *
   * TypeScript works on a plain array: there is no boundary to cross. The
   * WebAssembly run includes the crossing a single operation really pays:
   * writing the pixels into linear memory and, when the operation changes
   * them, reading them back out. Resetting the TypeScript input is not timed.
   */
  async amostrar(operacao: Operacao, caminho: Caminho, parametros: Parametros): Promise<Amostra> {
    const { original, trabalho, noModulo } = exigirTeste();
    if (caminho === 'servidor') {
      return amostrarServidor(operacao, parametros, original, trabalho, noModulo.largura, noModulo.altura);
    }
    if (caminho === 'typescript') {
      trabalho.set(original);
      const inicio = performance.now();
      executarEmTypeScript(operacao, trabalho, noModulo.largura, noModulo.altura, parametros);
      const calculoMs = performance.now() - inicio;
      return { totalMs: calculoMs, calculoMs, travessiaMs: 0 };
    }

    const inicio = performance.now();
    noModulo.escrever(original);
    const aposEntrada = performance.now();
    const paleta = executarNoModulo(operacao, noModulo, parametros);
    const aposCalculo = performance.now();
    if (!paleta) trabalho.set(noModulo.pixels());
    const fim = performance.now();
    const calculoMs = aposCalculo - aposEntrada;
    return { totalMs: fim - inicio, calculoMs, travessiaMs: fim - inicio - calculoMs };
  },
};

/**
 * In the editor the pixels are a view over the module's linear memory, so
 * TypeScript needs no copy either. Returns the raw palette when the
 * operation extracts one.
 */
function executarEmTypeScript(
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
