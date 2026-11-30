import type { ResumoProduto } from '../tipos/dominio';
import { ehEntregaExpressa } from './traducoes';

/*
 * The home page is built from one request with the whole catalog summary.
 * Every shelf is a different cut of the same list, so a single cached
 * response is enough for the full page to work offline.
 */

export const QUANTIDADE_DESTAQUES = 5;
export const QUANTIDADE_POR_PRATELEIRA = 12;

const emEstoque = (produto: ResumoProduto) => produto.disponibilidade !== 'esgotado';
const porDesconto = (a: ResumoProduto, b: ResumoProduto) => b.percentualDesconto - a.percentualDesconto;

// The best offer of each category, so the carousel never shows five phones.
export function selecionarDestaques(produtos: ResumoProduto[]): ResumoProduto[] {
  const vistas = new Set<string>();
  const destaques: ResumoProduto[] = [];
  for (const produto of [...produtos].filter(emEstoque).sort(porDesconto)) {
    if (vistas.has(produto.categoria)) continue;
    vistas.add(produto.categoria);
    destaques.push(produto);
    if (destaques.length === QUANTIDADE_DESTAQUES) break;
  }
  return destaques;
}

export function selecionarOfertas(produtos: ResumoProduto[], ignorar: ResumoProduto[] = []): ResumoProduto[] {
  const ids = new Set(ignorar.map((produto) => produto.id));
  return produtos
    .filter((produto) => emEstoque(produto) && !ids.has(produto.id))
    .sort(porDesconto)
    .slice(0, QUANTIDADE_POR_PRATELEIRA);
}

export function selecionarMaisBemAvaliados(produtos: ResumoProduto[]): ResumoProduto[] {
  return produtos
    .filter(emEstoque)
    .sort((a, b) => b.avaliacao - a.avaliacao)
    .slice(0, QUANTIDADE_POR_PRATELEIRA);
}

export function selecionarEntregaExpressa(produtos: ResumoProduto[]): ResumoProduto[] {
  return produtos
    .filter((produto) => emEstoque(produto) && ehEntregaExpressa(produto.envio))
    .sort(porDesconto)
    .slice(0, QUANTIDADE_POR_PRATELEIRA);
}

export function selecionarDaCategoria(produtos: ResumoProduto[], categoria: string): ResumoProduto[] {
  return produtos
    .filter((produto) => produto.categoria === categoria)
    .slice(0, QUANTIDADE_POR_PRATELEIRA);
}

// One picture per category for the shortcut tiles: the best-rated product,
// which tends to have the cleanest photo.
export function escolherImagensDeCategoria(produtos: ResumoProduto[]): Map<string, string> {
  const melhores = new Map<string, ResumoProduto>();
  for (const produto of produtos) {
    const atual = melhores.get(produto.categoria);
    if (!atual || produto.avaliacao > atual.avaliacao) melhores.set(produto.categoria, produto);
  }
  return new Map([...melhores].map(([categoria, produto]) => [categoria, produto.miniatura]));
}

export function calcularPrecoOriginal(precoCentavos: number, percentualDesconto: number): number {
  return Math.round(precoCentavos / (1 - percentualDesconto / 100));
}
