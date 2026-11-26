import { useEffect, useRef } from 'react';

const NOME_APLICACAO = 'Epicentro';

/* On the very first document load the browser already put focus at the top;
   only client-side navigations need focus moved by hand. */
let cargaInicial = true;

/**
 * Client-side navigation neither updates the title nor moves focus.
 * This hook restores both: the title for history, focus for keyboard users.
 * `chaveFoco` re-triggers focus when the view changes inside the same component.
 * `idAlternativo` names an element to focus when the heading is hidden by the layout.
 */
export function useTituloEFoco<T extends HTMLElement>(
  titulo: string,
  chaveFoco: string = '',
  idAlternativo?: string,
) {
  const referencia = useRef<T>(null);

  useEffect(() => {
    document.title = titulo ? `${titulo} · ${NOME_APLICACAO}` : NOME_APLICACAO;
  }, [titulo]);

  useEffect(() => {
    if (cargaInicial) {
      cargaInicial = false;
      return;
    }
    const alvo = referencia.current;
    const visivel = alvo !== null && alvo.offsetParent !== null;
    const destino = visivel || !idAlternativo ? alvo : document.getElementById(idAlternativo);
    destino?.focus({ preventScroll: true });
  }, [chaveFoco, idAlternativo]);

  return referencia;
}
