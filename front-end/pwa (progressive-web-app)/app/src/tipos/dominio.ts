/*
 * Domain types. The API speaks English and floats; the app speaks Portuguese
 * and integer cents. Translation happens once, in servicos/catalogo.ts.
 */

export type Disponibilidade = 'em-estoque' | 'estoque-baixo' | 'esgotado';

export interface Categoria {
  slug: string;
  nome: string;
}

export interface ResumoProduto {
  id: number;
  titulo: string;
  precoCentavos: number;
  percentualDesconto: number;
  estoque: number;
  disponibilidade: Disponibilidade;
  marca: string | null;
  categoria: string;
  avaliacao: number;
  miniatura: string;
  envio: string;
}

export interface Avaliacao {
  nota: number;
  comentario: string;
  data: string;
  autor: string;
}

export interface Produto extends ResumoProduto {
  descricao: string;
  imagens: string[];
  garantia: string;
  avaliacoes: Avaliacao[];
}

export interface PaginaProdutos {
  produtos: ResumoProduto[];
  total: number;
  pagina: number;
  totalPaginas: number;
}

export type Ordenacao = 'relevancia' | 'menor-preco' | 'maior-preco' | 'melhor-avaliacao';
