/*
 * The .wasm file has to be downloaded before anything runs, so its weight is
 * part of the bill: for a cheap operation used once, the download never pays
 * for itself. Recorded next to the timings.
 */

export interface TamanhoModulo {
  brutoBytes: number;
  /** What a server with gzip would send; computed here, independent of how the dev server serves it. */
  gzipBytes: number;
  /** Bytes that actually crossed the network on this load; 0 when served from cache. */
  transferidoBytes: number | null;
}

/** Reference link for the payback estimate: a modest mobile connection. */
export const BANDA_REFERENCIA_MBPS = 10;

async function medirGzip(bytes: ArrayBuffer): Promise<number> {
  const comprimido = new Blob([bytes]).stream().pipeThrough(new CompressionStream('gzip'));
  return (await new Response(comprimido).arrayBuffer()).byteLength;
}

/** Runs where the module was loaded, so its resource-timing entry is visible. */
export async function medirModulo(endereco: string): Promise<TamanhoModulo> {
  const absoluto = new URL(endereco, self.location.href).href;
  const entrada = performance.getEntriesByName(absoluto)[0] as PerformanceResourceTiming | undefined;
  // Same URL, so this is answered by the HTTP cache: no second download.
  const bytes = await (await fetch(absoluto)).arrayBuffer();
  return {
    brutoBytes: bytes.byteLength,
    gzipBytes: await medirGzip(bytes),
    transferidoBytes: entrada ? entrada.transferSize : null,
  };
}

export function calcularTempoDownloadMs(bytes: number, bandaMbps = BANDA_REFERENCIA_MBPS): number {
  return (bytes * 8) / (bandaMbps * 1_000_000) * 1000;
}

/**
 * How many runs until the time saved per run covers the download.
 * Null when WebAssembly saves nothing, i.e. it never pays off.
 */
export function calcularOperacoesParaPagar(downloadMs: number, economiaPorOperacaoMs: number): number | null {
  if (economiaPorOperacaoMs <= 0) return null;
  return Math.max(1, Math.ceil(downloadMs / economiaPorOperacaoMs));
}
