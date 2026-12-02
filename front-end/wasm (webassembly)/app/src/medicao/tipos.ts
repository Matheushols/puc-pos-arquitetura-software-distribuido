import type { Motor, Operacao, Parametros } from '../tipos';

/** Where the work happens: one of the two engines on the device, or a server. */
export type Caminho = Motor | 'servidor';

export interface TamanhoTeste {
  rotulo: string;
  largura: number;
  altura: number;
}

export interface CasoMedicao {
  operacao: Operacao;
  rotulo: string;
  parametros: Parametros;
}

/** One timed run, measured inside the worker. */
export interface Amostra {
  /** Everything the path needs to turn input pixels into a result. */
  totalMs: number;
  /** The computation alone. */
  calculoMs: number;
  /** Getting pixels into and out of the place where they are processed. */
  travessiaMs: number;
}

export interface ResultadoMedicao {
  operacao: Operacao;
  tamanho: string;
  caminho: Caminho;
  /** Median total of the measured runs, warm-up excluded. */
  medianaMs: number;
  calculoMs: number;
  travessiaMs: number;
  amostrasMs: number[];
}
