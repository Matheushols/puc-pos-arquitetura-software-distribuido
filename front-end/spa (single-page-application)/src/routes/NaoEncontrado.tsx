import { Link, useLocation } from 'react-router';
import { Cabecalho } from '../componentes/Cabecalho/Cabecalho';
import { useTituloEFoco } from '../hooks/useTituloEFoco';
import estilos from './Pagina.module.css';

/** 404 resolved on the client: the server returned index.html, the router decided this path means nothing. */
export default function NaoEncontrado() {
  const { pathname } = useLocation();
  const titulo = useTituloEFoco<HTMLHeadingElement>('Página não encontrada');

  return (
    <>
      <Cabecalho />
      <main className={estilos.pagina}>
        <p className={`${estilos.codigo} numerico`}>404</p>
        <h1 ref={titulo} tabIndex={-1}>
          Nada registrado neste endereço
        </h1>
        <p className={estilos.introducao}>
          O caminho <code>{pathname}</code> não corresponde a nenhuma visão do painel.
        </p>
        <Link to="/" className={estilos.voltar}>
          ← Voltar ao painel
        </Link>
      </main>
    </>
  );
}
