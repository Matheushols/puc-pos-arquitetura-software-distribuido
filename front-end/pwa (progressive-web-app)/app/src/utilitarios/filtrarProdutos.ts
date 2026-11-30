import type { Ordenacao, ResumoProduto } from '../tipos/dominio';

export interface FiltrosListagem {
  precoMaximoCentavos: number | null;
  somenteEmEstoque: boolean;
  ordenacao: Ordenacao;
}

export interface FaixaPreco {
  minimoCentavos: number;
  maximoCentavos: number;
}

const COMPARADORES: Record<Ordenacao, ((a: ResumoProduto, b: ResumoProduto) => number) | null> = {
  relevancia: null,
  'menor-preco': (a, b) => a.precoCentavos - b.precoCentavos,
  'maior-preco': (a, b) => b.precoCentavos - a.precoCentavos,
  'melhor-avaliacao': (a, b) => b.avaliacao - a.avaliacao,
};

export function calcularFaixaPreco(produtos: ResumoProduto[]): FaixaPreco {
  if (produtos.length === 0) return { minimoCentavos: 0, maximoCentavos: 0 };
  const precos = produtos.map((produto) => produto.precoCentavos);
  return { minimoCentavos: Math.min(...precos), maximoCentavos: Math.max(...precos) };
}

// Filtering runs on the client over the full category, so it keeps working
// offline once that category has been cached.
export function aplicarFiltros(produtos: ResumoProduto[], filtros: FiltrosListagem): ResumoProduto[] {
  const { precoMaximoCentavos, somenteEmEstoque, ordenacao } = filtros;
  const filtrados = produtos.filter((produto) => {
    if (precoMaximoCentavos !== null && produto.precoCentavos > precoMaximoCentavos) return false;
    if (somenteEmEstoque && produto.disponibilidade === 'esgotado') return false;
    return true;
  });

  const comparador = COMPARADORES[ordenacao];
  return comparador ? [...filtrados].sort(comparador) : filtrados;
}
