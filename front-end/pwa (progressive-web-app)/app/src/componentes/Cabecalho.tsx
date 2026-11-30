import { Link } from 'react-router';
import { BarraBusca } from './BarraBusca';
import estilos from './Cabecalho.module.css';

export function Cabecalho() {
  return (
    <header className={estilos.cabecalho}>
      <div className={estilos.conteudo}>
        <Link to="/" className={estilos.marca}>
          Bazar
        </Link>
        <div className={estilos.busca}>
          <BarraBusca />
        </div>
      </div>
    </header>
  );
}
