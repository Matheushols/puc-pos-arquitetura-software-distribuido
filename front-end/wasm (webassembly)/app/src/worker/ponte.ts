/*
 * The boundary between JavaScript and WebAssembly.
 *
 * The module allocates the pixel buffer inside its own linear memory and
 * hands back the address; JavaScript builds a view over that region and
 * writes pixels straight into it. Operations then receive only the handle,
 * and results are read from the same place. Pixels cross once per image,
 * not once per operation.
 *
 * Two traps handled here:
 * - Growing linear memory detaches the old ArrayBuffer, so every view built
 *   before an allocation points to nothing. Views are therefore never kept:
 *   `pixels()` builds a fresh one on every call, which costs nothing.
 * - Calling into the module per pixel would be the most expensive mistake
 *   possible. Nothing here is meant to be called inside a loop.
 */
import iniciarModulo, { Imagem } from 'nucleo';
import enderecoModulo from 'nucleo/nucleo_bg.wasm?url';

let memoria: WebAssembly.Memory | null = null;

/** Instantiates the module once; every later call reuses it. */
let carregamento: Promise<void> | null = null;

export function carregarModulo(): Promise<void> {
  carregamento ??= iniciarModulo({ module_or_path: enderecoModulo }).then((saida) => {
    memoria = saida.memory;
  });
  return carregamento;
}

export { enderecoModulo };

function exigirMemoria(): WebAssembly.Memory {
  if (!memoria) throw new Error('Módulo WebAssembly ainda não carregado.');
  return memoria;
}

/** An image whose pixels live inside the module's linear memory. */
export class ImagemNoModulo {
  readonly largura: number;
  readonly altura: number;
  readonly #imagem: Imagem;

  /** Allocation may grow linear memory: views from before are now stale. */
  constructor(largura: number, altura: number) {
    this.#imagem = new Imagem(largura, altura);
    this.largura = largura;
    this.altura = altura;
  }

  /** A fresh view over the pixels, valid until the next allocation. */
  pixels(): Uint8ClampedArray<ArrayBuffer> {
    const { buffer } = exigirMemoria();
    // Linear memory is a plain (non-shared) ArrayBuffer: no threads here.
    return new Uint8ClampedArray(buffer as ArrayBuffer, this.#imagem.ponteiro(), this.#imagem.tamanho);
  }

  /** The single crossing on the way in: one copy into linear memory. */
  escrever(origem: Uint8ClampedArray): void {
    this.pixels().set(origem);
  }

  aplicarCinza(): void {
    this.#imagem.aplicarCinza();
  }

  /** Allocates a temporary buffer inside the module: views from before are stale. */
  aplicarDesfoque(raio: number): void {
    this.#imagem.aplicarDesfoque(raio);
  }

  /** Only the few palette numbers cross back; the pixels stay in place. */
  extrairPaleta(cores: number): Uint32Array {
    return this.#imagem.extrairPaleta(cores);
  }

  /** Returns the buffer to the module's allocator. */
  liberar(): void {
    this.#imagem.free();
  }
}
