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
