/*
 * The conventional path, measured from inside the worker: upload the pixels,
 * let the server process them, download the result. Only the measurement
 * screen uses this, and only with the synthetic test image.
 */
import type { Operacao, Parametros } from '../tipos';
import type { Amostra } from './tipos';

export const ENDERECO_SERVIDOR = import.meta.env.VITE_ENDERECO_SERVIDOR ?? 'http://localhost:3002';

export async function verificarServidor(): Promise<boolean> {
  try {
    const resposta = await fetch(`${ENDERECO_SERVIDOR}/saude`, { cache: 'no-store' });
    return resposta.ok;
  } catch {
    return false;
  }
}

/** The server reports its own computation time; the rest is the network. */
function lerCalculoDoServidor(resposta: Response): number {
  const duracao = /calculo;dur=([\d.]+)/.exec(resposta.headers.get('Server-Timing') ?? '')?.[1];
  return duracao ? Number(duracao) : 0;
}

/**
 * Times the whole round trip. `destino` receives the downloaded pixels, so
 * the download is complete and comparable to reading back from the module.
 */
export async function amostrarServidor(
  operacao: Operacao,
  parametros: Parametros,
  original: Uint8ClampedArray<ArrayBuffer>,
  destino: Uint8ClampedArray,
  largura: number,
  altura: number,
): Promise<Amostra> {
  const consulta = new URLSearchParams({
    largura: String(largura),
    altura: String(altura),
    raio: String(parametros.raio),
    cores: String(parametros.cores),
  });
  const inicio = performance.now();
  const resposta = await fetch(`${ENDERECO_SERVIDOR}/processar/${operacao}?${consulta}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/octet-stream' },
    body: original,
    cache: 'no-store',
  });
  if (!resposta.ok) throw new Error(`O servidor de medição respondeu ${resposta.status}.`);
  if (operacao === 'paleta') await resposta.json();
  else destino.set(new Uint8Array(await resposta.arrayBuffer()));
  const totalMs = performance.now() - inicio;
  const calculoMs = lerCalculoDoServidor(resposta);
  return { totalMs, calculoMs, travessiaMs: totalMs - calculoMs };
}
