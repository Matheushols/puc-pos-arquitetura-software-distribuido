import { Link } from 'react-router';
import estilos from './Cabecalho.module.css';

export function Cabecalho() {
  return (
    <header className={estilos.cabecalho}>
      <div className={estilos.conteudo}>
        <Link to="/" className={estilos.marca}>
          Bazar
        </Link>
      </div>
    </header>
  );
}
