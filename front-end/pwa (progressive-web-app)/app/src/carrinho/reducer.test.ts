import { describe, expect, it } from 'vitest';
import type { ResumoProduto } from '../tipos/dominio';
import {
  CARRINHO_VAZIO,
  LIMITE_ITENS_CARRINHO,
  QUANTIDADE_MAXIMA_POR_ITEM,
  calcularSubtotalCentavos,
  contarUnidades,
  reducerCarrinho,
  temItemBloqueado,
  type EstadoCarrinho,
} from './reducer';

function criarProduto(id: number, extras: Partial<ResumoProduto> = {}): ResumoProduto {
  return {
    id,
    titulo: `Produto ${id}`,
    precoCentavos: 1_999,
    percentualDesconto: 0,
    estoque: 50,
    disponibilidade: 'em-estoque',
    marca: null,
    categoria: 'beauty',
    avaliacao: 4,
    miniatura: '',
    envio: '',
    ...extras,
  };
}

function adicionar(estado: EstadoCarrinho, produto: ResumoProduto, quantidade = 1) {
  return reducerCarrinho(estado, { tipo: 'adicionar', produto, quantidade });
}

describe('reducerCarrinho', () => {
  it('soma quantidade quando o produto ja esta no carrinho', () => {
    const estado = adicionar(adicionar(CARRINHO_VAZIO, criarProduto(1), 2), criarProduto(1), 3);
    expect(estado.itens).toHaveLength(1);
    expect(estado.itens[0]?.quantidade).toBe(5);
  });

  it('limita a quantidade ao teto por item e ao estoque', () => {
    const muitas = adicionar(CARRINHO_VAZIO, criarProduto(1), 99);
    expect(muitas.itens[0]?.quantidade).toBe(QUANTIDADE_MAXIMA_POR_ITEM);

    const poucoEstoque = adicionar(CARRINHO_VAZIO, criarProduto(2, { estoque: 3 }), 8);
    expect(poucoEstoque.itens[0]?.quantidade).toBe(3);
  });

  it('nao adiciona produto esgotado', () => {
    const estado = adicionar(CARRINHO_VAZIO, criarProduto(1, { estoque: 0 }));
    expect(estado.itens).toHaveLength(0);
  });

  it('respeita o limite de itens distintos', () => {
    let estado = CARRINHO_VAZIO;
    for (let id = 1; id <= LIMITE_ITENS_CARRINHO + 5; id += 1) estado = adicionar(estado, criarProduto(id));
    expect(estado.itens).toHaveLength(LIMITE_ITENS_CARRINHO);
  });

  it('remove o item quando a quantidade chega a zero', () => {
    const estado = reducerCarrinho(adicionar(CARRINHO_VAZIO, criarProduto(1)), {
      tipo: 'alterar-quantidade',
      id: 1,
      quantidade: 0,
    });
    expect(estado.itens).toHaveLength(0);
  });

  it('calcula unidades e subtotal em centavos inteiros', () => {
    const estado = adicionar(
      adicionar(CARRINHO_VAZIO, criarProduto(1, { precoCentavos: 999 }), 3),
      criarProduto(2, { precoCentavos: 1 }),
    );
    expect(contarUnidades(estado.itens)).toBe(4);
    expect(calcularSubtotalCentavos(estado.itens)).toBe(2_998);
  });
});

describe('reconciliacao', () => {
  const base = adicionar(CARRINHO_VAZIO, criarProduto(1, { precoCentavos: 1_000 }), 3);

  it('atualiza o preco e sinaliza a mudanca sem alterar a quantidade', () => {
    const estado = reducerCarrinho(base, {
      tipo: 'reconciliar',
      conferencias: [{ id: 1, atual: { precoCentavos: 1_200, estoque: 50 } }],
    });
    expect(estado.itens[0]).toMatchObject({
      precoCentavos: 1_200,
      quantidade: 3,
      aviso: { tipo: 'preco-alterado', precoAnteriorCentavos: 1_000 },
    });
    expect(temItemBloqueado(estado.itens)).toBe(false);
  });

  it('mantem o aviso de preco ate o usuario dispensar', () => {
    const conferencia = { id: 1, atual: { precoCentavos: 1_200, estoque: 50 } };
    const primeira = reducerCarrinho(base, { tipo: 'reconciliar', conferencias: [conferencia] });
    const segunda = reducerCarrinho(primeira, { tipo: 'reconciliar', conferencias: [conferencia] });
    expect(segunda.itens[0]?.aviso?.tipo).toBe('preco-alterado');

    const dispensado = reducerCarrinho(segunda, { tipo: 'dispensar-aviso', id: 1 });
    expect(dispensado.itens[0]?.aviso).toBeUndefined();
  });

  it('bloqueia o pagamento quando o estoque nao cobre a quantidade', () => {
    const estado = reducerCarrinho(base, {
      tipo: 'reconciliar',
      conferencias: [{ id: 1, atual: { precoCentavos: 1_000, estoque: 2 } }],
    });
    expect(estado.itens[0]?.aviso).toEqual({ tipo: 'estoque-insuficiente', disponivel: 2 });
    expect(temItemBloqueado(estado.itens)).toBe(true);

    const ajustado = reducerCarrinho(estado, { tipo: 'alterar-quantidade', id: 1, quantidade: 2 });
    expect(ajustado.itens[0]?.aviso).toBeUndefined();
  });

  it('sinaliza produto que saiu do catalogo', () => {
    const estado = reducerCarrinho(base, { tipo: 'reconciliar', conferencias: [{ id: 1, atual: null }] });
    expect(estado.itens[0]?.aviso).toEqual({ tipo: 'fora-de-venda' });
  });
});
