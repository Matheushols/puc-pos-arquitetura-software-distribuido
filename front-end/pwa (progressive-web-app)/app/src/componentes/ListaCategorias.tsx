import { NavLink } from 'react-router';
import type { Categoria } from '../tipos/dominio';
import estilos from './ListaCategorias.module.css';

const QUANTIDADE_ESQUELETOS = 10;

export function ListaCategorias({ categorias }: { categorias?: Categoria[] }) {
  return (
    <nav aria-labelledby="titulo-categorias" className={estilos.navegacao}>
      <h2 id="titulo-categorias" className={estilos.titulo}>
        Categorias
      </h2>
      <ul className={estilos.lista}>
        {categorias
          ? categorias.map((categoria) => (
              <li key={categoria.slug}>
                <NavLink
                  to={`/categoria/${categoria.slug}`}
                  className={({ isActive }) => (isActive ? `${estilos.item} ${estilos.ativo}` : estilos.item)}
                >
                  {categoria.nome}
                </NavLink>
              </li>
            ))
          : Array.from({ length: QUANTIDADE_ESQUELETOS }, (_, indice) => (
              <li key={indice} aria-hidden="true" className={`esqueleto ${estilos.esqueleto}`} />
            ))}
      </ul>
    </nav>
  );
}
