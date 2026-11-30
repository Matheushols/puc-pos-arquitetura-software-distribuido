import type { ResumoProduto } from '../tipos/dominio';

// The same limits are enforced again by the checkout service; here they only
// keep the interface from offering something the service would refuse.
export const LIMITE_ITENS_CARRINHO = 20;
export const QUANTIDADE_MAXIMA_POR_ITEM = 10;

/*
 * Title, price and thumbnail are kept only so the cart can be shown offline.
 * The stored price is never sent to checkout: the service looks it up again.
 */
export interface ItemCarrinho {
  id: number;
  quantidade: number;
  titulo: string;
  precoCentavos: number;
  miniatura: string;
  estoque: number;
}

export interface EstadoCarrinho {
  itens: ItemCarrinho[];
}

export type AcaoCarrinho =
  | { tipo: 'adicionar'; produto: ResumoProduto; quantidade: number }
  | { tipo: 'remover'; id: number }
  | { tipo: 'alterar-quantidade'; id: number; quantidade: number }
  | { tipo: 'limpar' };

export const CARRINHO_VAZIO: EstadoCarrinho = { itens: [] };

export function limitarQuantidade(quantidade: number, estoque: number): number {
  const teto = Math.min(QUANTIDADE_MAXIMA_POR_ITEM, Math.max(estoque, 0));
  return Math.min(Math.max(Math.trunc(quantidade), 0), teto);
}

function paraItem(produto: ResumoProduto, quantidade: number): ItemCarrinho {
  return {
    id: produto.id,
    quantidade,
    titulo: produto.titulo,
    precoCentavos: produto.precoCentavos,
    miniatura: produto.miniatura,
    estoque: produto.estoque,
  };
}

function adicionar(estado: EstadoCarrinho, produto: ResumoProduto, quantidade: number): EstadoCarrinho {
  const existente = estado.itens.find((item) => item.id === produto.id);

  if (!existente) {
    if (estado.itens.length >= LIMITE_ITENS_CARRINHO) return estado;
    const inicial = limitarQuantidade(quantidade, produto.estoque);
    if (inicial === 0) return estado;
    return { itens: [...estado.itens, paraItem(produto, inicial)] };
  }

  const somada = limitarQuantidade(existente.quantidade + quantidade, produto.estoque);
  return {
    itens: estado.itens.map((item) => (item.id === produto.id ? paraItem(produto, somada) : item)),
  };
}

function alterarQuantidade(estado: EstadoCarrinho, id: number, quantidade: number): EstadoCarrinho {
  const itens = estado.itens
    .map((item) => (item.id === id ? { ...item, quantidade: limitarQuantidade(quantidade, item.estoque) } : item))
    .filter((item) => item.quantidade > 0);
  return { itens };
}

export function reducerCarrinho(estado: EstadoCarrinho, acao: AcaoCarrinho): EstadoCarrinho {
  switch (acao.tipo) {
    case 'adicionar':
      return adicionar(estado, acao.produto, acao.quantidade);
    case 'remover':
      return { itens: estado.itens.filter((item) => item.id !== acao.id) };
    case 'alterar-quantidade':
      return alterarQuantidade(estado, acao.id, acao.quantidade);
    case 'limpar':
      return CARRINHO_VAZIO;
  }
}

export function contarUnidades(itens: ItemCarrinho[]): number {
  return itens.reduce((total, item) => total + item.quantidade, 0);
}

// Display only. The amount charged is computed by the checkout service.
export function calcularSubtotalCentavos(itens: ItemCarrinho[]): number {
  return itens.reduce((total, item) => total + item.precoCentavos * item.quantidade, 0);
}
