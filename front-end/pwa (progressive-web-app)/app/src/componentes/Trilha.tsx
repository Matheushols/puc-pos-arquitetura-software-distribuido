import { Link } from 'react-router';
import estilos from './Trilha.module.css';

export interface ItemTrilha {
  rotulo: string;
  endereco?: string;
}

export function Trilha({ itens }: { itens: ItemTrilha[] }) {
  return (
    <nav aria-label="Trilha de navegação" className={estilos.trilha}>
      <ol className={estilos.lista}>
        <li>
          <Link to="/">Início</Link>
        </li>
        {itens.map((item, indice) => {
          const ehUltimo = indice === itens.length - 1;
          return (
            <li key={item.rotulo}>
              <span aria-hidden="true" className={estilos.separador}>
                ›
              </span>
              {item.endereco && !ehUltimo ? (
                <Link to={item.endereco}>{item.rotulo}</Link>
              ) : (
                <span aria-current={ehUltimo ? 'page' : undefined}>{item.rotulo}</span>
              )}
            </li>
          );
        })}
      </ol>
    </nav>
  );
}
