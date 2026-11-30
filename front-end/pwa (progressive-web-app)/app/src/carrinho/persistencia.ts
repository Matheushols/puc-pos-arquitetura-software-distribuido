import type { ItemCarrinho } from './reducer';

/*
 * IndexedDB instead of localStorage: the cart is written on every click, and
 * localStorage is synchronous, blocking the main thread on each write.
 * IndexedDB is asynchronous and survives closing the tab, the browser and a
 * device restart.
 */
const NOME_BANCO = 'bazar';
const VERSAO_BANCO = 1;
const LOJA_CARRINHO = 'carrinho';
const CHAVE_ITENS = 'itens';

let conexao: Promise<IDBDatabase> | null = null;

function abrirBanco(): Promise<IDBDatabase> {
  return new Promise((resolver, rejeitar) => {
    const pedido = indexedDB.open(NOME_BANCO, VERSAO_BANCO);
    pedido.onupgradeneeded = () => pedido.result.createObjectStore(LOJA_CARRINHO);
    pedido.onsuccess = () => resolver(pedido.result);
    pedido.onerror = () => rejeitar(pedido.error);
  });
}

function obterBanco(): Promise<IDBDatabase> {
  conexao ??= abrirBanco().catch((erro: unknown) => {
    conexao = null;
    throw erro;
  });
  return conexao;
}

function ehItemValido(valor: unknown): valor is ItemCarrinho {
  if (typeof valor !== 'object' || valor === null) return false;
  const item = valor as Record<string, unknown>;
  return (
    Number.isInteger(item.id) &&
    Number.isInteger(item.quantidade) &&
    Number.isInteger(item.precoCentavos) &&
    Number.isInteger(item.estoque) &&
    typeof item.titulo === 'string' &&
    typeof item.miniatura === 'string'
  );
}

// Whatever is on disk may come from an older version of the app, so it is
// checked before it reaches the reducer.
function lerItensValidos(valor: unknown): ItemCarrinho[] {
  return Array.isArray(valor) ? valor.filter(ehItemValido) : [];
}

export async function lerItens(): Promise<ItemCarrinho[]> {
  const banco = await obterBanco();
  return new Promise((resolver, rejeitar) => {
    const pedido = banco.transaction(LOJA_CARRINHO, 'readonly').objectStore(LOJA_CARRINHO).get(CHAVE_ITENS);
    pedido.onsuccess = () => resolver(lerItensValidos(pedido.result));
    pedido.onerror = () => rejeitar(pedido.error);
  });
}

export async function gravarItens(itens: ItemCarrinho[]): Promise<void> {
  const banco = await obterBanco();
  return new Promise((resolver, rejeitar) => {
    const transacao = banco.transaction(LOJA_CARRINHO, 'readwrite');
    transacao.objectStore(LOJA_CARRINHO).put(itens, CHAVE_ITENS);
    transacao.oncomplete = () => resolver();
    transacao.onerror = () => rejeitar(transacao.error);
  });
}
