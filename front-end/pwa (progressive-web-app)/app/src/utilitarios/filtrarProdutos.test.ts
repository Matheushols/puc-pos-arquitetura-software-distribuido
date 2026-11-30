import { describe, expect, it } from 'vitest';
import type { ResumoProduto } from '../tipos/dominio';
import { aplicarFiltros, calcularFaixaPreco } from './filtrarProdutos';

function criarProduto(id: number, precoCentavos: number, extras: Partial<ResumoProduto> = {}): ResumoProduto {
  return {
    id,
    titulo: `Produto ${id}`,
    precoCentavos,
    percentualDesconto: 0,
    estoque: 10,
    disponibilidade: 'em-estoque',
    marca: null,
    categoria: 'beauty',
    avaliacao: 4,
    miniatura: '',
    envio: '',
    ...extras,
  };
}

const PRODUTOS = [
  criarProduto(1, 5_000, { avaliacao: 3 }),
  criarProduto(2, 1_000, { disponibilidade: 'esgotado', estoque: 0 }),
  criarProduto(3, 3_000, { avaliacao: 5 }),
];

describe('aplicarFiltros', () => {
  it('remove produtos acima do preco maximo', () => {
    const resultado = aplicarFiltros(PRODUTOS, {
      precoMaximoCentavos: 3_000,
      somenteEmEstoque: false,
      ordenacao: 'relevancia',
    });
    expect(resultado.map((produto) => produto.id)).toEqual([2, 3]);
  });

  it('remove esgotados quando pedido', () => {
    const resultado = aplicarFiltros(PRODUTOS, {
      precoMaximoCentavos: null,
      somenteEmEstoque: true,
      ordenacao: 'menor-preco',
    });
    expect(resultado.map((produto) => produto.id)).toEqual([3, 1]);
  });

  it('ordena sem alterar a lista original', () => {
    const resultado = aplicarFiltros(PRODUTOS, {
      precoMaximoCentavos: null,
      somenteEmEstoque: false,
      ordenacao: 'melhor-avaliacao',
    });
    expect(resultado.map((produto) => produto.id)).toEqual([3, 2, 1]);
    expect(PRODUTOS.map((produto) => produto.id)).toEqual([1, 2, 3]);
  });
});

describe('calcularFaixaPreco', () => {
  it('devolve o menor e o maior preco', () => {
    expect(calcularFaixaPreco(PRODUTOS)).toEqual({ minimoCentavos: 1_000, maximoCentavos: 5_000 });
  });
});
