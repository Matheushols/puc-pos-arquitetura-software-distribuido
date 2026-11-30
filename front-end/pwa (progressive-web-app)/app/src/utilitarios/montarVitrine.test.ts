import { describe, expect, it } from 'vitest';
import type { ResumoProduto } from '../tipos/dominio';
import {
  QUANTIDADE_DESTAQUES,
  escolherImagensDeCategoria,
  resumirPromocoesPorCategoria,
  selecionarDestaques,
  selecionarEntregaExpressa,
  selecionarOfertas,
} from './montarVitrine';

function criarProduto(id: number, extras: Partial<ResumoProduto> = {}): ResumoProduto {
  return {
    id,
    titulo: `Produto ${id}`,
    precoCentavos: 1_000,
    percentualDesconto: 5,
    estoque: 10,
    disponibilidade: 'em-estoque',
    marca: null,
    categoria: `categoria-${id}`,
    avaliacao: 4,
    miniatura: `https://exemplo/${id}.webp`,
    envio: 'Entrega em 1 semana',
    ...extras,
  };
}

describe('selecionarDestaques', () => {
  it('pega a maior oferta de cada categoria, sem repetir categoria', () => {
    const produtos = [
      criarProduto(1, { categoria: 'smartphones', percentualDesconto: 19 }),
      criarProduto(2, { categoria: 'smartphones', percentualDesconto: 18 }),
      criarProduto(3, { categoria: 'laptops', percentualDesconto: 12 }),
    ];
    expect(selecionarDestaques(produtos).map((produto) => produto.id)).toEqual([1, 3]);
  });

  it('ignora esgotados e respeita o limite', () => {
    const produtos = Array.from({ length: 10 }, (_, indice) => criarProduto(indice + 1));
    produtos[0] = criarProduto(1, { disponibilidade: 'esgotado', percentualDesconto: 50 });
    const destaques = selecionarDestaques(produtos);
    expect(destaques).toHaveLength(QUANTIDADE_DESTAQUES);
    expect(destaques.map((produto) => produto.id)).not.toContain(1);
  });
});

describe('selecionarOfertas', () => {
  it('ordena por desconto e nao repete o que ja esta no carrossel', () => {
    const produtos = [
      criarProduto(1, { percentualDesconto: 10 }),
      criarProduto(2, { percentualDesconto: 19 }),
      criarProduto(3, { percentualDesconto: 15 }),
    ];
    const ofertas = selecionarOfertas(produtos, [produtos[1] as ResumoProduto]);
    expect(ofertas.map((produto) => produto.id)).toEqual([3, 1]);
  });
});

describe('selecionarEntregaExpressa', () => {
  it('mantem apenas entrega em 24 horas', () => {
    const produtos = [criarProduto(1, { envio: 'Entrega em 24 horas' }), criarProduto(2)];
    expect(selecionarEntregaExpressa(produtos).map((produto) => produto.id)).toEqual([1]);
  });
});

describe('escolherImagensDeCategoria', () => {
  it('usa a miniatura do produto mais bem avaliado da categoria', () => {
    const produtos = [
      criarProduto(1, { categoria: 'beauty', avaliacao: 3 }),
      criarProduto(2, { categoria: 'beauty', avaliacao: 5 }),
    ];
    expect(escolherImagensDeCategoria(produtos).get('beauty')).toBe('https://exemplo/2.webp');
  });
});

describe('resumirPromocoesPorCategoria', () => {
  it('ordena categorias pela quantidade de ofertas e ignora descontos pequenos', () => {
    const produtos = [
      criarProduto(1, { categoria: 'beauty', percentualDesconto: 16 }),
      criarProduto(2, { categoria: 'beauty', percentualDesconto: 18.7 }),
      criarProduto(3, { categoria: 'laptops', percentualDesconto: 19 }),
      criarProduto(4, { categoria: 'tops', percentualDesconto: 5 }),
    ];
    const promocoes = resumirPromocoesPorCategoria(produtos);
    expect(promocoes.map((promocao) => promocao.categoria)).toEqual(['beauty', 'laptops']);
    expect(promocoes[0]).toMatchObject({ maiorDesconto: 18, quantidadeEmOferta: 2 });
  });
});
