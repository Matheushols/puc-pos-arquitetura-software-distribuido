import { createContext, useEffect, useMemo, useReducer, type ReactNode } from 'react';
import type { ResumoProduto } from '../tipos/dominio';
import { gravarItens, lerItens } from './persistencia';
import { CARRINHO_VAZIO, reducerCarrinho, type ItemCarrinho } from './reducer';

export interface ValorCarrinho {
  itens: ItemCarrinho[];
  estaCarregado: boolean;
  adicionar: (produto: ResumoProduto, quantidade: number) => void;
  remover: (id: number) => void;
  alterarQuantidade: (id: number, quantidade: number) => void;
  limpar: () => void;
}

export const CarrinhoContexto = createContext<ValorCarrinho | null>(null);

function avisarFalhaDePersistencia(erro: unknown) {
  // Private browsing can deny IndexedDB. The cart still works in memory.
  console.warn('Carrinho sem persistência local', erro);
}

export function ProvedorCarrinho({ children }: { children: ReactNode }) {
  const [estado, despachar] = useReducer(reducerCarrinho, CARRINHO_VAZIO);

  useEffect(() => {
    let estaAtivo = true;
    lerItens()
      .then((itens) => estaAtivo && despachar({ tipo: 'carregar', itens }))
      .catch((erro: unknown) => {
        avisarFalhaDePersistencia(erro);
        if (estaAtivo) despachar({ tipo: 'carregar', itens: [] });
      });
    return () => {
      estaAtivo = false;
    };
  }, []);

  // Mirrors every change to disk, but only after the saved cart was read:
  // writing earlier would overwrite it with the empty initial state.
  useEffect(() => {
    if (!estado.estaCarregado) return;
    gravarItens(estado.itens).catch(avisarFalhaDePersistencia);
  }, [estado]);

  // dispatch never changes, so the actions are created once. Pages can then
  // list them as effect dependencies without re-running on every cart change.
  const acoes = useMemo(
    () => ({
      adicionar: (produto: ResumoProduto, quantidade: number) => despachar({ tipo: 'adicionar', produto, quantidade }),
      remover: (id: number) => despachar({ tipo: 'remover', id }),
      alterarQuantidade: (id: number, quantidade: number) => despachar({ tipo: 'alterar-quantidade', id, quantidade }),
      limpar: () => despachar({ tipo: 'limpar' }),
    }),
    [],
  );

  const valor = useMemo<ValorCarrinho>(
    () => ({ ...acoes, itens: estado.itens, estaCarregado: estado.estaCarregado }),
    [acoes, estado],
  );

  return <CarrinhoContexto value={valor}>{children}</CarrinhoContexto>;
}
