import { useEffect, useRef } from 'react';
import { useLocation } from 'react-router';

const NOME_APLICACAO = 'Epicentro';
/** React Router gives the entry loaded with the document this key. */
const CHAVE_CARGA_INICIAL = 'default';

/* Once the user has navigated on the client, every view change moves focus,
   including a return to the very first history entry. */
let jaNavegouNoCliente = false;

function devePularFoco(chaveLocalizacao: string): boolean {
  if (chaveLocalizacao !== CHAVE_CARGA_INICIAL) jaNavegouNoCliente = true;
  return !jaNavegouNoCliente;
}

/**
 * Client-side navigation neither updates the title nor moves focus.
 * This hook restores both: the title for history, focus for keyboard users.
 * On the first document load the browser already handles focus, so it is left alone.
 * `chaveFoco` re-triggers focus when the view changes inside the same component.
 * `idAlternativo` names an element to focus when the heading is hidden by the layout.
 */
export function useTituloEFoco<T extends HTMLElement>(
  titulo: string,
  chaveFoco: string = '',
  idAlternativo?: string,
) {
  const referencia = useRef<T>(null);
  const { key: chaveLocalizacao } = useLocation();

  useEffect(() => {
    document.title = titulo ? `${titulo} · ${NOME_APLICACAO}` : NOME_APLICACAO;
  }, [titulo]);

  useEffect(() => {
    if (devePularFoco(chaveLocalizacao)) return;
    const alvo = referencia.current;
    const visivel = alvo !== null && alvo.offsetParent !== null;
    const destino = visivel || !idAlternativo ? alvo : document.getElementById(idAlternativo);
    destino?.focus({ preventScroll: true });
  }, [chaveFoco, idAlternativo, chaveLocalizacao]);

  return referencia;
}
