export type Operacao = 'cinza' | 'desfoque' | 'paleta';

export type Motor = 'typescript' | 'webassembly';

export interface DescricaoOperacao {
  id: Operacao;
  nome: string;
}

export interface Parametros {
  /** Blur radius in pixels. */
  raio: number;
  /** Number of dominant colours to extract. */
  cores: number;
}

export interface CorDominante {
  vermelho: number;
  verde: number;
  azul: number;
  /** Share of the image's pixels, from 0 to 1. */
  proporcao: number;
}

export type Pixels = Uint8ClampedArray<ArrayBuffer>;

export interface ResultadoOperacao {
  /** Processing time only, measured inside the worker. */
  tempoMs: number;
  /** New pixels, for operations that transform the image. */
  pixels?: Pixels;
  /** Extracted colours, for the palette, which leaves the image as it is. */
  paleta?: CorDominante[];
}

/** Last processing time per engine for the operation on screen. */
export type TemposPorMotor = Partial<Record<Motor, number>>;
