import type { ResumoProduto } from '../tipos/dominio';

// The same limits are enforced again by the checkout service; here they only
// keep the interface from offering something the service would refuse.
export const LIMITE_ITENS_CARRINHO = 20;
export const QUANTIDADE_MAXIMA_POR_ITEM = 10;

/*
 * Title, price and thumbnail are kept only so the cart can be shown offline.
 * The stored price is never sent to checkout: the service looks it up again.
 */
export type AvisoItem =
  | { tipo: 'preco-alterado'; precoAnteriorCentavos: number }
  | { tipo: 'estoque-insuficiente'; disponivel: number }
  | { tipo: 'sem-estoque' }
  | { tipo: 'fora-de-venda' };

export interface ItemCarrinho {
  id: number;
  quantidade: number;
  titulo: string;
  precoCentavos: number;
  miniatura: string;
  estoque: number;
  aviso?: AvisoItem;
}

export interface Conferencia {
  id: number;
  // Null when the product no longer exists in the catalog.
  atual: { precoCentavos: number; estoque: number } | null;
}

export interface EstadoCarrinho {
  itens: ItemCarrinho[];
  estaCarregado: boolean;
}

export type AcaoCarrinho =
  | { tipo: 'adicionar'; produto: ResumoProduto; quantidade: number }
  | { tipo: 'remover'; id: number }
  | { tipo: 'alterar-quantidade'; id: number; quantidade: number }
  | { tipo: 'limpar' }
  | { tipo: 'carregar'; itens: ItemCarrinho[] }
  | { tipo: 'reconciliar'; conferencias: Conferencia[] }
  | { tipo: 'dispensar-aviso'; id: number };

export const CARRINHO_VAZIO: EstadoCarrinho = { itens: [], estaCarregado: false };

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
    return { ...estado, itens: [...estado.itens, paraItem(produto, inicial)] };
  }

  const somada = limitarQuantidade(existente.quantidade + quantidade, produto.estoque);
  return {
    ...estado,
    itens: estado.itens.map((item) => (item.id === produto.id ? paraItem(produto, somada) : item)),
  };
}

function comQuantidade(item: ItemCarrinho, quantidade: number): ItemCarrinho {
  const ajustado = { ...item, quantidade: limitarQuantidade(quantidade, item.estoque) };
  // Lowering the quantity to what is in stock resolves a stock notice.
  if (ajustado.aviso?.tipo === 'estoque-insuficiente' && ajustado.quantidade <= ajustado.estoque) {
    delete ajustado.aviso;
  }
  return ajustado;
}

function alterarQuantidade(estado: EstadoCarrinho, id: number, quantidade: number): EstadoCarrinho {
  const itens = estado.itens
    .map((item) => (item.id === id ? comQuantidade(item, quantidade) : item))
    .filter((item) => item.quantidade > 0);
  return { ...estado, itens };
}

// Items added in the few milliseconds before the saved cart is read are kept,
// on top of what was saved.
function carregar(estado: EstadoCarrinho, salvos: ItemCarrinho[]): EstadoCarrinho {
  const idsAtuais = new Set(estado.itens.map((item) => item.id));
  const preservados = salvos.filter((item) => !idsAtuais.has(item.id));
  return { itens: [...preservados, ...estado.itens].slice(0, LIMITE_ITENS_CARRINHO), estaCarregado: true };
}

function calcularAviso(item: ItemCarrinho, atual: Conferencia['atual']): AvisoItem | undefined {
  if (!atual) return { tipo: 'fora-de-venda' };
  if (atual.estoque <= 0) return { tipo: 'sem-estoque' };
  if (atual.estoque < item.quantidade) return { tipo: 'estoque-insuficiente', disponivel: atual.estoque };
  if (atual.precoCentavos !== item.precoCentavos) {
    return { tipo: 'preco-alterado', precoAnteriorCentavos: item.precoCentavos };
  }
  // A price notice outlives later checks until the user dismisses it, so a
  // second reconciliation cannot erase it before it was seen.
  return item.aviso?.tipo === 'preco-alterado' ? item.aviso : undefined;
}

function conferirItem(item: ItemCarrinho, atual: Conferencia['atual']): ItemCarrinho {
  const aviso = calcularAviso(item, atual);
  const atualizado = atual ? { ...item, precoCentavos: atual.precoCentavos, estoque: atual.estoque } : { ...item };
  if (aviso) return { ...atualizado, aviso };
  delete atualizado.aviso;
  return atualizado;
}

// Quantities are never changed behind the user's back: problems are flagged
// on the row and the user decides.
function reconciliar(estado: EstadoCarrinho, conferencias: Conferencia[]): EstadoCarrinho {
  const porId = new Map(conferencias.map((conferencia) => [conferencia.id, conferencia.atual]));
  const itens = estado.itens.map((item) => (porId.has(item.id) ? conferirItem(item, porId.get(item.id) ?? null) : item));
  return { ...estado, itens };
}

function dispensarAviso(estado: EstadoCarrinho, id: number): EstadoCarrinho {
  const itens = estado.itens.map((item) => {
    if (item.id !== id || item.aviso?.tipo !== 'preco-alterado') return item;
    const semAviso = { ...item };
    delete semAviso.aviso;
    return semAviso;
  });
  return { ...estado, itens };
}

export function temItemBloqueado(itens: ItemCarrinho[]): boolean {
  return itens.some((item) => item.aviso !== undefined && item.aviso.tipo !== 'preco-alterado');
}

export function reducerCarrinho(estado: EstadoCarrinho, acao: AcaoCarrinho): EstadoCarrinho {
  switch (acao.tipo) {
    case 'adicionar':
      return adicionar(estado, acao.produto, acao.quantidade);
    case 'remover':
      return { ...estado, itens: estado.itens.filter((item) => item.id !== acao.id) };
    case 'alterar-quantidade':
      return alterarQuantidade(estado, acao.id, acao.quantidade);
    case 'limpar':
      return estado.itens.length === 0 ? estado : { ...estado, itens: [] };
    case 'carregar':
      return carregar(estado, acao.itens);
    case 'reconciliar':
      return reconciliar(estado, acao.conferencias);
    case 'dispensar-aviso':
      return dispensarAviso(estado, acao.id);
  }
}

export function contarUnidades(itens: ItemCarrinho[]): number {
  return itens.reduce((total, item) => total + item.quantidade, 0);
}

// Display only. The amount charged is computed by the checkout service.
export function calcularSubtotalCentavos(itens: ItemCarrinho[]): number {
  return itens.reduce((total, item) => total + item.precoCentavos * item.quantidade, 0);
}
