import { createContext, useEffect, useMemo, useReducer, useRef, type ReactNode } from 'react';
import { useOnline } from '../hooks/useOnline';
import { consultarSituacaoAtual } from '../servicos/catalogo';
import type { ResumoProduto } from '../tipos/dominio';
import { gravarItens, lerItens } from './persistencia';
import { CARRINHO_VAZIO, reducerCarrinho, type Conferencia, type ItemCarrinho } from './reducer';

export interface ValorCarrinho {
  itens: ItemCarrinho[];
  estaCarregado: boolean;
  adicionar: (produto: ResumoProduto, quantidade: number) => void;
  remover: (id: number) => void;
  alterarQuantidade: (id: number, quantidade: number) => void;
  limpar: () => void;
  dispensarAviso: (id: number) => void;
}

export const CarrinhoContexto = createContext<ValorCarrinho | null>(null);

function avisarFalhaDePersistencia(erro: unknown) {
  // Private browsing can deny IndexedDB. The cart still works in memory.
  console.warn('Carrinho sem persistência local', erro);
}

// Products whose check failed (network dropped midway) are simply skipped
// and checked again next time.
async function conferirItens(ids: number[]): Promise<Conferencia[]> {
  const resultados = await Promise.allSettled(ids.map((id) => consultarSituacaoAtual(id)));
  return resultados.flatMap((resultado, indice) =>
    resultado.status === 'fulfilled' ? [{ id: ids[indice] as number, atual: resultado.value }] : [],
  );
}

export function ProvedorCarrinho({ children }: { children: ReactNode }) {
  const [estado, despachar] = useReducer(reducerCarrinho, CARRINHO_VAZIO);
  const estaOnline = useOnline();
  const itensAtuais = useRef(estado.itens);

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

  useEffect(() => {
    itensAtuais.current = estado.itens;
  });

  // Prices and stock saved in the cart may be days old. Whenever the app
  // starts online or the connection comes back, every item is checked against
  // the catalog, so changes are flagged before the user heads to payment.
  useEffect(() => {
    if (!estaOnline || !estado.estaCarregado) return;
    const ids = itensAtuais.current.map((item) => item.id);
    if (ids.length === 0) return;

    let estaAtivo = true;
    conferirItens(ids).then((conferencias) => {
      if (estaAtivo) despachar({ tipo: 'reconciliar', conferencias });
    });
    return () => {
      estaAtivo = false;
    };
  }, [estaOnline, estado.estaCarregado]);

  // dispatch never changes, so the actions are created once. Pages can then
  // list them as effect dependencies without re-running on every cart change.
  const acoes = useMemo(
    () => ({
      adicionar: (produto: ResumoProduto, quantidade: number) => despachar({ tipo: 'adicionar', produto, quantidade }),
      remover: (id: number) => despachar({ tipo: 'remover', id }),
      alterarQuantidade: (id: number, quantidade: number) => despachar({ tipo: 'alterar-quantidade', id, quantidade }),
      limpar: () => despachar({ tipo: 'limpar' }),
      dispensarAviso: (id: number) => despachar({ tipo: 'dispensar-aviso', id }),
    }),
    [],
  );

  const valor = useMemo<ValorCarrinho>(
    () => ({ ...acoes, itens: estado.itens, estaCarregado: estado.estaCarregado }),
    [acoes, estado],
  );

  return <CarrinhoContexto value={valor}>{children}</CarrinhoContexto>;
}
