import { createContext, useMemo, useReducer, type ReactNode } from 'react';
import type { ResumoProduto } from '../tipos/dominio';
import { CARRINHO_VAZIO, reducerCarrinho, type ItemCarrinho } from './reducer';

export interface ValorCarrinho {
  itens: ItemCarrinho[];
  adicionar: (produto: ResumoProduto, quantidade: number) => void;
  remover: (id: number) => void;
  alterarQuantidade: (id: number, quantidade: number) => void;
  limpar: () => void;
}

export const CarrinhoContexto = createContext<ValorCarrinho | null>(null);

export function ProvedorCarrinho({ children }: { children: ReactNode }) {
  const [estado, despachar] = useReducer(reducerCarrinho, CARRINHO_VAZIO);

  const valor = useMemo<ValorCarrinho>(
    () => ({
      itens: estado.itens,
      adicionar: (produto, quantidade) => despachar({ tipo: 'adicionar', produto, quantidade }),
      remover: (id) => despachar({ tipo: 'remover', id }),
      alterarQuantidade: (id, quantidade) => despachar({ tipo: 'alterar-quantidade', id, quantidade }),
      limpar: () => despachar({ tipo: 'limpar' }),
    }),
    [estado.itens],
  );

  return <CarrinhoContexto value={valor}>{children}</CarrinhoContexto>;
}
