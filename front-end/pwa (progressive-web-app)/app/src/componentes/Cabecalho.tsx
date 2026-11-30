import { Link } from 'react-router';
import { AlternadorTema } from './AlternadorTema';
import { BarraBusca } from './BarraBusca';
import { IndicadorCarrinho } from './IndicadorCarrinho';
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
        <div className={estilos.acoes}>
          <AlternadorTema />
          <IndicadorCarrinho />
        </div>
      </div>
    </header>
  );
}
