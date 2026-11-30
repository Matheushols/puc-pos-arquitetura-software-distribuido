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

  const valor = useMemo<ValorCarrinho>(
    () => ({
      itens: estado.itens,
      estaCarregado: estado.estaCarregado,
      adicionar: (produto, quantidade) => despachar({ tipo: 'adicionar', produto, quantidade }),
      remover: (id) => despachar({ tipo: 'remover', id }),
      alterarQuantidade: (id, quantidade) => despachar({ tipo: 'alterar-quantidade', id, quantidade }),
      limpar: () => despachar({ tipo: 'limpar' }),
    }),
    [estado],
  );

  return <CarrinhoContexto value={valor}>{children}</CarrinhoContexto>;
}
