/*
 * Shapes the application works with. Components only ever see these: a change
 * in the API is absorbed by the normalization in lib/artic.ts.
 */

export interface Imagem {
  id: string;
  largura: number | null;
  altura: number | null;
  textoAlternativo: string | null;
  miniaturaEmbutida: string | null;
}

export interface Obra {
  id: number;
  titulo: string;
  artista: string | null;
  data: string | null;
  imagem: Imagem | null;
}

export interface FichaObra extends Obra {
  artistaCompleto: string | null;
  origem: string | null;
  tecnica: string | null;
  dimensoes: string | null;
  credito: string | null;
  departamento: string | null;
  classificacao: string | null;
  estilo: string | null;
  estaEmDominioPublico: boolean;
  termos: string[];
  paragrafosDescricao: string[];
}

export interface ResultadoBusca {
  obras: Obra[];
  total: number;
  pagina: number;
  totalPaginas: number;
}

export interface FiltrosBusca {
  termo: string;
  departamento: string | null;
  pagina: number;
}
