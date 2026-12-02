/*
 * Dominant palette by k-means, twin of nucleo/src/paleta.rs.
 *
 * It does not transform the image: it extracts information from it, the
 * kind of analysis usually done on a server, here done on the device. Every
 * iteration walks all pixels and measures each against every centroid, so
 * the work is pixels x colours x iterations.
 *
 * Deterministic on both sides: centroids start at evenly spaced pixels, sums
 * of integers in f64 are exact, and ties go to the lowest index.
 */

export const CORES_MAXIMAS = 16;
export const ITERACOES_MAXIMAS = 20;

/** Stops once no centroid moves by half a level or more on any channel. */
const DESLOCAMENTO_MINIMO = 0.5;

/** `[r, g, b, pixel count]` per colour, in centroid order; same layout the module returns. */
export function extrairPaleta(pixels: Uint8ClampedArray, cores: number): Uint32Array {
  const total = pixels.length >> 2;
  if (total === 0) return new Uint32Array(0);
  const quantidade = Math.min(Math.max(cores, 1), CORES_MAXIMAS);
  const centroides = escolherCentroidesIniciais(pixels, total, quantidade);
  const contagens = new Uint32Array(quantidade);
  const somas = new Float64Array(quantidade * 3);

  for (let iteracao = 0; iteracao < ITERACOES_MAXIMAS; iteracao++) {
    somas.fill(0);
    contagens.fill(0);
    for (let i = 0; i < pixels.length; i += 4) {
      const vermelho = pixels[i]!;
      const verde = pixels[i + 1]!;
      const azul = pixels[i + 2]!;
      const grupo = encontrarMaisProximo(centroides, vermelho, verde, azul);
      somas[grupo * 3]! += vermelho;
      somas[grupo * 3 + 1]! += verde;
      somas[grupo * 3 + 2]! += azul;
      contagens[grupo]!++;
    }
    if (recalcularCentroides(centroides, somas, contagens) < DESLOCAMENTO_MINIMO) break;
  }

  const resultado = new Uint32Array(quantidade * 4);
  for (let cor = 0; cor < quantidade; cor++) {
    resultado[cor * 4] = Math.round(centroides[cor * 3]!);
    resultado[cor * 4 + 1] = Math.round(centroides[cor * 3 + 1]!);
    resultado[cor * 4 + 2] = Math.round(centroides[cor * 3 + 2]!);
    resultado[cor * 4 + 3] = contagens[cor]!;
  }
  return resultado;
}

/** Colour c starts at pixel floor((2c + 1) * n / (2k)): spread evenly. */
function escolherCentroidesIniciais(pixels: Uint8ClampedArray, total: number, quantidade: number): Float64Array {
  const centroides = new Float64Array(quantidade * 3);
  for (let cor = 0; cor < quantidade; cor++) {
    const indice = Math.floor(((2 * cor + 1) * total) / (2 * quantidade)) * 4;
    centroides[cor * 3] = pixels[indice]!;
    centroides[cor * 3 + 1] = pixels[indice + 1]!;
    centroides[cor * 3 + 2] = pixels[indice + 2]!;
  }
  return centroides;
}

function encontrarMaisProximo(centroides: Float64Array, vermelho: number, verde: number, azul: number): number {
  let melhor = 0;
  let menorDistancia = Infinity;
  for (let cor = 0; cor < centroides.length / 3; cor++) {
    const dv = vermelho - centroides[cor * 3]!;
    const dg = verde - centroides[cor * 3 + 1]!;
    const da = azul - centroides[cor * 3 + 2]!;
    const distancia = dv * dv + dg * dg + da * da;
    if (distancia < menorDistancia) {
      menorDistancia = distancia;
      melhor = cor;
    }
  }
  return melhor;
}

/**
 * Moves each centroid to the mean of its pixels; an empty group keeps its
 * centroid. Returns the largest per-channel move.
 */
function recalcularCentroides(centroides: Float64Array, somas: Float64Array, contagens: Uint32Array): number {
  let maior = 0;
  for (let cor = 0; cor < contagens.length; cor++) {
    const contagem = contagens[cor]!;
    if (contagem === 0) continue;
    for (let canal = 0; canal < 3; canal++) {
      const posicao = cor * 3 + canal;
      const novo = somas[posicao]! / contagem;
      maior = Math.max(maior, Math.abs(novo - centroides[posicao]!));
      centroides[posicao] = novo;
    }
  }
  return maior;
}
