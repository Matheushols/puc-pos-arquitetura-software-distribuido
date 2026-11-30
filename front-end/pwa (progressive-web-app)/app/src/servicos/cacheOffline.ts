import { NOMES_CACHE } from '../pwa/nomesCache';
import type { Categoria, ResumoProduto } from '../tipos/dominio';
import { traduzirCategoria } from '../utilitarios/traducoes';
import { paraResumo, type ListaProdutosApi, type ProdutoApi } from './catalogo';

/*
 * Reads what the service worker already stored. The page only reads the
 * cache; deciding what goes in stays with the worker.
 */

const PADRAO_CATEGORIA = /^\/products\/category\/([^/?]+)/;

function ehListaDeProdutos(corpo: unknown): corpo is ListaProdutosApi {
  return typeof corpo === 'object' && corpo !== null && Array.isArray((corpo as ListaProdutosApi).products);
}

function ehProduto(corpo: unknown): corpo is ProdutoApi {
  return typeof corpo === 'object' && corpo !== null && typeof (corpo as ProdutoApi).id === 'number';
}

async function lerCorpos(nomeCache: string): Promise<unknown[]> {
  if (!('caches' in window)) return [];
  const cache = await caches.open(nomeCache);
  const pedidos = await cache.keys();
  const respostas = await Promise.all(pedidos.map((pedido) => cache.match(pedido)));
  const corpos = await Promise.all(respostas.map((resposta) => resposta?.json().catch(() => null)));
  return corpos.filter((corpo) => corpo !== null && corpo !== undefined);
}

function extrairProdutos(corpos: unknown[]): ProdutoApi[] {
  return corpos.flatMap((corpo) => {
    if (ehListaDeProdutos(corpo)) return corpo.products;
    if (ehProduto(corpo)) return [corpo];
    return [];
  });
}

function removerDuplicados(produtos: ProdutoApi[]): ResumoProduto[] {
  const porId = new Map<number, ResumoProduto>();
  for (const produto of produtos) {
    if (!porId.has(produto.id)) porId.set(produto.id, paraResumo(produto));
  }
  return [...porId.values()];
}

// Accents and case are ignored, so "relogio" still finds "Relógio".
function normalizar(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase();
}

export async function listarProdutosVisitados(): Promise<ResumoProduto[]> {
  return removerDuplicados(extrairProdutos(await lerCorpos(NOMES_CACHE.produtos)));
}

export async function listarCategoriasVisitadas(): Promise<Categoria[]> {
  if (!('caches' in window)) return [];
  const cache = await caches.open(NOMES_CACHE.catalogo);
  const slugs = new Set<string>();
  for (const pedido of await cache.keys()) {
    const slug = PADRAO_CATEGORIA.exec(new URL(pedido.url).pathname)?.[1];
    if (slug) slugs.add(decodeURIComponent(slug));
  }
  return [...slugs]
    .map((slug) => ({ slug, nome: traduzirCategoria(slug) }))
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'));
}

export async function buscarNoCache(termo: string): Promise<ResumoProduto[]> {
  const [listas, detalhes] = await Promise.all([
    lerCorpos(NOMES_CACHE.catalogo),
    lerCorpos(NOMES_CACHE.produtos),
  ]);
  const produtos = removerDuplicados(extrairProdutos([...listas, ...detalhes]));
  const procurado = normalizar(termo);

  return produtos.filter((produto) =>
    [produto.titulo, produto.marca ?? '', traduzirCategoria(produto.categoria)].some((campo) =>
      normalizar(campo).includes(procurado),
    ),
  );
}
