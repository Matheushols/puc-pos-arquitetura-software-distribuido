import { Outlet } from 'react-router';
import { AvisoAtualizacao } from './AvisoAtualizacao';
import { Cabecalho } from './Cabecalho';
import estilos from './Layout.module.css';

export function Layout() {
  return (
    <>
      <a href="#conteudo" className={estilos.pularParaConteudo}>
        Pular para o conteúdo
      </a>
      <Cabecalho />
      <main id="conteudo" className={estilos.principal} tabIndex={-1}>
        <Outlet />
      </main>
      <AvisoAtualizacao />
    </>
  );
}
