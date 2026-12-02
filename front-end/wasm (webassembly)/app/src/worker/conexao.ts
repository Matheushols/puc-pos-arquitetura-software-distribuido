import { wrap, type Remote } from 'comlink';
import type { Processador } from './processador';

export interface Conexao {
  processador: Remote<Processador>;
  encerrar: () => void;
}

export function conectarProcessador(): Conexao {
  const worker = new Worker(new URL('./processador.ts', import.meta.url), { type: 'module', name: 'processador' });
  return {
    processador: wrap<Processador>(worker),
    encerrar: () => worker.terminate(),
  };
}

export class OperacaoCancelada extends Error {
  constructor() {
    super('Operação cancelada.');
    this.name = 'OperacaoCancelada';
  }
}

/**
 * A computation running inside the worker cannot be interrupted from outside;
 * cancelling means terminating the worker. A call to a terminated worker never
 * settles, so the caller races it against the abort signal instead.
 */
export function aguardarOuCancelar<T>(promessa: Promise<T>, sinal: AbortSignal): Promise<T> {
  if (sinal.aborted) return Promise.reject(new OperacaoCancelada());
  return new Promise<T>((resolver, rejeitar) => {
    const aoAbortar = () => rejeitar(new OperacaoCancelada());
    sinal.addEventListener('abort', aoAbortar, { once: true });
    promessa.then(resolver, rejeitar).finally(() => sinal.removeEventListener('abort', aoAbortar));
  });
}
