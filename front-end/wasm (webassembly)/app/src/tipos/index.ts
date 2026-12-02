export type Operacao = 'cinza' | 'desfoque';

export type Motor = 'typescript' | 'webassembly';

export interface DescricaoOperacao {
  id: Operacao;
  nome: string;
}

export interface Parametros {
  /** Blur radius in pixels. */
  raio: number;
}

export type Pixels = Uint8ClampedArray<ArrayBuffer>;

export interface ResultadoOperacao {
  pixels: Pixels;
  /** Processing time only, measured inside the worker. */
  tempoMs: number;
}

/** Last processing time per engine for the operation on screen. */
export type TemposPorMotor = Partial<Record<Motor, number>>;
