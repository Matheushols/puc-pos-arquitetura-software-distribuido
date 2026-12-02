export type Operacao = 'cinza';

export interface DescricaoOperacao {
  id: Operacao;
  nome: string;
}

export type Pixels = Uint8ClampedArray<ArrayBuffer>;

export interface ResultadoOperacao {
  pixels: Pixels;
  /** Processing time only, measured inside the worker. */
  tempoMs: number;
}
