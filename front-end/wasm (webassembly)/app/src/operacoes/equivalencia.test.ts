/*
 * The premise of the experiment: both implementations of each operation run
 * the same algorithm. This test feeds the same pixels to the TypeScript
 * function and to the compiled module, through the same zero-copy bridge
 * the worker uses, and compares the results.
 */
import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { beforeAll, describe, expect, it } from 'vitest';
import { Imagem, initSync } from 'nucleo';
import { converterEmCinza } from './cinza';
import { desfocar } from './desfocar';
import { extrairPaleta } from './extrairPaleta';

const LARGURA = 64;
const ALTURA = 48;

let memoria: WebAssembly.Memory;

beforeAll(() => {
  const caminho = createRequire(import.meta.url).resolve('nucleo/nucleo_bg.wasm');
  memoria = initSync({ module: readFileSync(caminho) }).memory;
});

/** Deterministic noise, so failures reproduce. */
function gerarPixels(semente = 7): Uint8ClampedArray {
  const pixels = new Uint8ClampedArray(LARGURA * ALTURA * 4);
  let estado = semente;
  for (let i = 0; i < pixels.length; i++) {
    estado = (Math.imul(estado, 1_103_515_245) + 12_345) >>> 0;
    pixels[i] = estado >>> 24;
  }
  return pixels;
}

function visao(imagem: Imagem): Uint8ClampedArray {
  return new Uint8ClampedArray(memoria.buffer, imagem.ponteiro(), imagem.tamanho);
}

function executarNoModulo(origem: Uint8ClampedArray, operar: (imagem: Imagem) => void): Uint8ClampedArray {
  const imagem = new Imagem(LARGURA, ALTURA);
  try {
    visao(imagem).set(origem);
    operar(imagem);
    return visao(imagem).slice();
  } finally {
    imagem.free();
  }
}

describe('equivalência entre TypeScript e WebAssembly', () => {
  it('tons de cinza produzem os mesmos bytes', () => {
    const emTypeScript = gerarPixels();
    const emWebAssembly = executarNoModulo(gerarPixels(), (imagem) => imagem.aplicarCinza());
    converterEmCinza(emTypeScript);
    expect(emWebAssembly).toEqual(emTypeScript);
  });

  it.each([1, 3, 8, 20])('desfoque de raio %i produz os mesmos bytes', (raio) => {
    const emTypeScript = gerarPixels();
    const emWebAssembly = executarNoModulo(gerarPixels(), (imagem) => imagem.aplicarDesfoque(raio));
    desfocar(emTypeScript, LARGURA, ALTURA, raio);
    expect(emWebAssembly).toEqual(emTypeScript);
  });

  it.each([2, 8, 16])('paleta de %i cores produz os mesmos centroides e contagens', (cores) => {
    const pixels = gerarPixels();
    let emWebAssembly: Uint32Array = new Uint32Array(0);
    executarNoModulo(pixels, (imagem) => {
      emWebAssembly = imagem.extrairPaleta(cores);
    });
    expect(emWebAssembly).toEqual(extrairPaleta(pixels, cores));
  });
});
