/*
 * Server-side view of the catalog. Every amount charged is computed here, from
 * the catalog, never from anything the browser sent: a price coming from the
 * client could be edited to buy a laptop for one cent.
 */

const API_CATALOGO = 'https://dummyjson.com';

export interface ProdutoCobravel {
  id: number;
  titulo: string;
  precoCentavos: number;
  estoque: number;
  miniatura: string;
}

export type BuscarProduto = (id: number) => Promise<ProdutoCobravel | null>;

export interface ItemPedido {
  id: number;
  quantidade: number;
}

export interface LinhaCobranca {
  produto: ProdutoCobravel;
  quantidade: number;
  totalCentavos: number;
}

export interface Cobranca {
  linhas: LinhaCobranca[];
  totalCentavos: number;
}

export type Problema =
  | { id: number; motivo: 'inexistente' }
  | { id: number; motivo: 'sem-estoque' }
  | { id: number; motivo: 'estoque-insuficiente'; disponivel: number };

export class ErroCobranca extends Error {
  readonly problemas: Problema[];

  constructor(problemas: Problema[]) {
    super('Itens do carrinho não podem ser cobrados');
    this.problemas = problemas;
  }
}

export class ErroCatalogoIndisponivel extends Error {}

interface ProdutoApi {
  id: number;
  title: string;
  price: number;
  stock: number;
  thumbnail: string;
}

// Dollars arrive as floats; Stripe works in integer cents. The conversion
// happens once, at this boundary, and only integers flow from here on.
function converterParaCentavos(valorEmDolar: number): number {
  return Math.round(valorEmDolar * 100);
}

export const buscarProdutoNoCatalogo: BuscarProduto = async (id) => {
  let resposta: Response;
  try {
    resposta = await fetch(`${API_CATALOGO}/products/${id}?select=title,price,stock,thumbnail`);
  } catch {
    throw new ErroCatalogoIndisponivel('Catálogo fora do ar');
  }

  if (resposta.status === 404) return null;
  if (!resposta.ok) throw new ErroCatalogoIndisponivel(`Catálogo respondeu ${resposta.status}`);

  const produto = (await resposta.json()) as ProdutoApi;
  return {
    id: produto.id,
    titulo: produto.title,
    precoCentavos: converterParaCentavos(produto.price),
    estoque: produto.stock,
    miniatura: produto.thumbnail,
  };
};

function verificarDisponibilidade(item: ItemPedido, produto: ProdutoCobravel | null): Problema | null {
  if (!produto) return { id: item.id, motivo: 'inexistente' };
  if (produto.estoque <= 0) return { id: item.id, motivo: 'sem-estoque' };
  if (produto.estoque < item.quantidade) {
    return { id: item.id, motivo: 'estoque-insuficiente', disponivel: produto.estoque };
  }
  return null;
}

export async function montarCobranca(itens: ItemPedido[], buscarProduto: BuscarProduto): Promise<Cobranca> {
  const produtos = await Promise.all(itens.map((item) => buscarProduto(item.id)));

  const problemas = itens
    .map((item, indice) => verificarDisponibilidade(item, produtos[indice] ?? null))
    .filter((problema): problema is Problema => problema !== null);
  if (problemas.length > 0) throw new ErroCobranca(problemas);

  const linhas = itens.map((item, indice) => {
    const produto = produtos[indice] as ProdutoCobravel;
    return { produto, quantidade: item.quantidade, totalCentavos: produto.precoCentavos * item.quantidade };
  });

  return {
    linhas,
    totalCentavos: linhas.reduce((total, linha) => total + linha.totalCentavos, 0),
  };
}
