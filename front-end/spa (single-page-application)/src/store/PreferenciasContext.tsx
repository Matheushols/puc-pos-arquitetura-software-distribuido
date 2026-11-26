import { createContext, useContext, useEffect, useReducer, type Dispatch, type ReactNode } from 'react';
import type { Acao } from './acoes';
import { carregarPreferencias, salvarPreferencias } from './persistencia';
import { reducerPreferencias, type Preferencias } from './reducer';

/* State and dispatch live in separate contexts so components that only
   dispatch do not re-render when preferences change. */
const EstadoContext = createContext<Preferencias | null>(null);
const DespachoContext = createContext<Dispatch<Acao> | null>(null);

export function PreferenciasProvider({ children }: { children: ReactNode }) {
  const [preferencias, despachar] = useReducer(reducerPreferencias, undefined, carregarPreferencias);

  useEffect(() => {
    salvarPreferencias(preferencias);
  }, [preferencias]);

  return (
    <EstadoContext.Provider value={preferencias}>
      <DespachoContext.Provider value={despachar}>{children}</DespachoContext.Provider>
    </EstadoContext.Provider>
  );
}

function exigirContexto<T>(valor: T | null, nome: string): T {
  if (valor === null) throw new Error(`${nome} must be used inside <PreferenciasProvider>.`);
  return valor;
}

export function usePreferencias(): Preferencias {
  return exigirContexto(useContext(EstadoContext), 'usePreferencias');
}

export function useDespacho(): Dispatch<Acao> {
  return exigirContexto(useContext(DespachoContext), 'useDespacho');
}
