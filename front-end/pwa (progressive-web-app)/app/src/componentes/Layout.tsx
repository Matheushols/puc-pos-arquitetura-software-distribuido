import { Outlet } from 'react-router';
import { AvisoAtualizacao } from './AvisoAtualizacao';
import { BotaoInstalar } from './BotaoInstalar';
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
        <BotaoInstalar />
        <Outlet />
      </main>
      <AvisoAtualizacao />
    </>
  );
}
