import type {
  Avaliacao,
  Categoria,
  Disponibilidade,
  Ordenacao,
  PaginaProdutos,
  Produto,
  ResumoProduto,
} from '../tipos/dominio';
import { converterParaCentavos } from '../utilitarios/formatarPreco';
import { traduzirCategoria, traduzirEnvio, traduzirGarantia } from '../utilitarios/traducoes';

export const API_CATALOGO = 'https://dummyjson.com';
export const PRODUTOS_POR_PAGINA = 20;

// Asking only for the fields the grid shows keeps every cached response small,
// which matters once the service worker starts keeping them.
const CAMPOS_RESUMO = [
  'title',
  'price',
  'discountPercentage',
  'stock',
  'availabilityStatus',
  'brand',
  'category',
  'rating',
  'thumbnail',
  'shippingInformation',
].join(',');

const PARAMETROS_ORDENACAO: Record<Ordenacao, string> = {
  relevancia: '',
  'menor-preco': '&sortBy=price&order=asc',
  'maior-preco': '&sortBy=price&order=desc',
  'melhor-avaliacao': '&sortBy=rating&order=desc',
};

export type MotivoErroCatalogo = 'sem-conexao' | 'nao-encontrado' | 'falha';

export class ErroCatalogo extends Error {
  readonly motivo: MotivoErroCatalogo;

  constructor(motivo: MotivoErroCatalogo) {
    super(`Falha ao consultar o catálogo: ${motivo}`);
    this.motivo = motivo;
  }
}

export interface ProdutoApi {
  id: number;
  title: string;
  description?: string;
  price: number;
  discountPercentage: number;
  stock: number;
  availabilityStatus: string;
  brand?: string;
  category: string;
  rating: number;
  thumbnail: string;
  images?: string[];
  shippingInformation: string;
  warrantyInformation?: string;
  reviews?: { rating: number; comment: string; date: string; reviewerName: string }[];
}

export interface ListaProdutosApi {
  products: ProdutoApi[];
  total: number;
  skip: number;
  limit: number;
}

interface CategoriaApi {
  slug: string;
}

export function ehSemConexao(erro: unknown): boolean {
  return erro instanceof ErroCatalogo && erro.motivo === 'sem-conexao';
}

async function buscarJson<T>(caminho: string, opcoes?: RequestInit): Promise<T> {
  let resposta: Response;
  try {
    resposta = await fetch(`${API_CATALOGO}${caminho}`, opcoes);
  } catch (erro) {
    if (erro instanceof DOMException && erro.name === 'AbortError') throw erro;
    // A rejected fetch means neither the network nor the service worker cache
    // could answer: for the user that is always "not available offline".
    throw new ErroCatalogo('sem-conexao');
  }

  if (resposta.status === 404) throw new ErroCatalogo('nao-encontrado');
  if (!resposta.ok) throw new ErroCatalogo('falha');
  return (await resposta.json()) as T;
}

function traduzirDisponibilidade(status: string, estoque: number): Disponibilidade {
  if (estoque <= 0 || status === 'Out of Stock') return 'esgotado';
  if (status === 'Low Stock') return 'estoque-baixo';
  return 'em-estoque';
}

export function paraResumo(produto: ProdutoApi): ResumoProduto {
  return {
    id: produto.id,
    titulo: produto.title,
    precoCentavos: converterParaCentavos(produto.price),
    percentualDesconto: produto.discountPercentage,
    estoque: produto.stock,
    disponibilidade: traduzirDisponibilidade(produto.availabilityStatus, produto.stock),
    marca: produto.brand ?? null,
    categoria: produto.category,
    avaliacao: produto.rating,
    miniatura: produto.thumbnail,
    envio: traduzirEnvio(produto.shippingInformation),
  };
}

function paraAvaliacao(avaliacao: NonNullable<ProdutoApi['reviews']>[number]): Avaliacao {
  return {
    nota: avaliacao.rating,
    comentario: avaliacao.comment,
    data: avaliacao.date,
    autor: avaliacao.reviewerName,
  };
}

function paraProduto(produto: ProdutoApi): Produto {
  return {
    ...paraResumo(produto),
    descricao: produto.description ?? '',
    imagens: produto.images?.length ? produto.images : [produto.thumbnail],
    garantia: traduzirGarantia(produto.warrantyInformation ?? ''),
    avaliacoes: (produto.reviews ?? []).map(paraAvaliacao),
  };
}

export async function listarCategorias(sinal?: AbortSignal): Promise<Categoria[]> {
  const categorias = await buscarJson<CategoriaApi[]>('/products/categories', { signal: sinal });
  return categorias
    .map((categoria) => ({ slug: categoria.slug, nome: traduzirCategoria(categoria.slug) }))
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'));
}

export async function listarProdutos(
  { pagina, ordenacao }: { pagina: number; ordenacao: Ordenacao },
  sinal?: AbortSignal,
): Promise<PaginaProdutos> {
  const inicio = (pagina - 1) * PRODUTOS_POR_PAGINA;
  const caminho =
    `/products?limit=${PRODUTOS_POR_PAGINA}&skip=${inicio}&select=${CAMPOS_RESUMO}` +
    PARAMETROS_ORDENACAO[ordenacao];
  const lista = await buscarJson<ListaProdutosApi>(caminho, { signal: sinal });

  return {
    produtos: lista.products.map(paraResumo),
    total: lista.total,
    pagina,
    totalPaginas: Math.max(1, Math.ceil(lista.total / PRODUTOS_POR_PAGINA)),
  };
}

// The whole catalog summary (about 60 KB) in one request. The home page cuts
// every shelf out of it, and one cached response keeps the page usable offline.
export async function listarVitrine(sinal?: AbortSignal): Promise<ResumoProduto[]> {
  const lista = await buscarJson<ListaProdutosApi>(`/products?limit=0&select=${CAMPOS_RESUMO}`, { signal: sinal });
  return lista.products.map(paraResumo);
}

export async function listarPorCategoria(slug: string, sinal?: AbortSignal): Promise<ResumoProduto[]> {
  // Categories hold a few dozen items at most, so the whole set comes at once
  // and the price filter runs locally, also offline.
  const caminho = `/products/category/${encodeURIComponent(slug)}?limit=0&select=${CAMPOS_RESUMO}`;
  const lista = await buscarJson<ListaProdutosApi>(caminho, { signal: sinal });
  if (lista.total === 0) throw new ErroCatalogo('nao-encontrado');
  return lista.products.map(paraResumo);
}

export async function buscarProdutos(termo: string, sinal?: AbortSignal): Promise<ResumoProduto[]> {
  const caminho = `/products/search?q=${encodeURIComponent(termo)}&limit=0&select=${CAMPOS_RESUMO}`;
  const lista = await buscarJson<ListaProdutosApi>(caminho, { signal: sinal });
  return lista.products.map(paraResumo);
}

export interface SituacaoAtualProduto {
  id: number;
  precoCentavos: number;
  estoque: number;
}

/*
 * Fresh price and stock for cart reconciliation. no-store makes the service
 * worker let the request through untouched and skips the HTTP cache too: a
 * cached answer here would defeat the whole check. Null means the product no
 * longer exists.
 */
export async function consultarSituacaoAtual(id: number): Promise<SituacaoAtualProduto | null> {
  try {
    const produto = await buscarJson<ProdutoApi>(`/products/${id}?select=price,stock`, { cache: 'no-store' });
    return { id, precoCentavos: converterParaCentavos(produto.price), estoque: produto.stock };
  } catch (erro) {
    if (erro instanceof ErroCatalogo && erro.motivo === 'nao-encontrado') return null;
    throw erro;
  }
}

export async function obterProduto(id: number, sinal?: AbortSignal): Promise<Produto> {
  const produto = await buscarJson<ProdutoApi>(`/products/${id}`, { signal: sinal });
  return paraProduto(produto);
}
