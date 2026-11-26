import { useEffect, useRef } from 'react';

const NOME_APLICACAO = 'Epicentro';

/* On the very first document load the browser already put focus at the top;
   only client-side navigations need focus moved by hand. */
let cargaInicial = true;

/**
 * Client-side navigation neither updates the title nor moves focus.
 * This hook restores both: the title for history, focus for keyboard users.
 * `chaveFoco` re-triggers focus when the view changes inside the same component.
 */
export function useTituloEFoco<T extends HTMLElement>(titulo: string, chaveFoco: string = '') {
  const referencia = useRef<T>(null);

  useEffect(() => {
    document.title = titulo ? `${titulo} · ${NOME_APLICACAO}` : NOME_APLICACAO;
  }, [titulo]);

  useEffect(() => {
    if (cargaInicial) {
      cargaInicial = false;
      return;
    }
    referencia.current?.focus({ preventScroll: true });
  }, [chaveFoco]);

  return referencia;
}
