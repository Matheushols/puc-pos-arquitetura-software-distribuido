import { z } from 'zod';
import type { ItemPedido } from './catalogo.js';

// Mirrors the limits in the app's cart reducer. The app enforces them for
// convenience; this is where they are enforced for real.
export const LIMITE_ITENS_CARRINHO = 20;
export const QUANTIDADE_MAXIMA_POR_ITEM = 10;

/*
 * Only id and quantity are read. Any other field, a price included, is
 * dropped by the schema before the rest of the code ever sees it.
 */
const esquemaItem = z.object({
  id: z.number().int().positive(),
  quantidade: z.number().int().min(1).max(QUANTIDADE_MAXIMA_POR_ITEM),
});

export const esquemaPedido = z.object({
  itens: z.array(esquemaItem).min(1).max(LIMITE_ITENS_CARRINHO),
});

// The same product listed twice becomes one line, so the per-item ceiling
// cannot be bypassed by splitting it.
export function agruparItens(itens: ItemPedido[]): ItemPedido[] {
  const porId = new Map<number, number>();
  for (const item of itens) porId.set(item.id, (porId.get(item.id) ?? 0) + item.quantidade);
  return [...porId].map(([id, quantidade]) => ({ id, quantidade }));
}

export function ehQuantidadeDentroDoLimite(itens: ItemPedido[]): boolean {
  return itens.every((item) => item.quantidade <= QUANTIDADE_MAXIMA_POR_ITEM);
}

export const PADRAO_ID_SESSAO = /^cs_(test|live)_[A-Za-z0-9]+$/;
