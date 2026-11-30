import { useEffect, useRef } from 'react';
import { Outlet, useLocation } from 'react-router';
import { AvisoAtualizacao } from './AvisoAtualizacao';
import { BotaoInstalar } from './BotaoInstalar';
import { Cabecalho } from './Cabecalho';
import estilos from './Layout.module.css';

// On a client-side route change the browser neither scrolls up nor moves
// focus, so keyboard and screen reader users would stay on the old link.
// Focus goes to the main region of the new page instead.
function useFocoNaTrocaDeRota() {
  const { pathname } = useLocation();
  const principal = useRef<HTMLElement>(null);
  const ehPrimeiraRota = useRef(true);

  useEffect(() => {
    if (ehPrimeiraRota.current) {
      ehPrimeiraRota.current = false;
      return;
    }
    window.scrollTo(0, 0);
    principal.current?.focus({ preventScroll: true });
  }, [pathname]);

  return principal;
}

export function Layout() {
  const principal = useFocoNaTrocaDeRota();

  return (
    <>
      <a href="#conteudo" className={estilos.pularParaConteudo}>
        Pular para o conteúdo
      </a>
      <Cabecalho />
      <main id="conteudo" ref={principal} className={estilos.principal} tabIndex={-1}>
        <BotaoInstalar />
        <Outlet />
      </main>
      <AvisoAtualizacao />
    </>
  );
}
