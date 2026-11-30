import { NavLink } from 'react-router';
import estilos from './NavegacaoPrincipal.module.css';

const LINKS = [
  { rotulo: 'Ofertas do dia', endereco: '/ofertas' },
  { rotulo: 'Smartphones', endereco: '/categoria/smartphones' },
  { rotulo: 'Notebooks', endereco: '/categoria/laptops' },
  { rotulo: 'Beleza', endereco: '/categoria/beauty' },
  { rotulo: 'Fragrâncias', endereco: '/categoria/fragrances' },
  { rotulo: 'Decoração', endereco: '/categoria/home-decoration' },
  { rotulo: 'Esportes', endereco: '/categoria/sports-accessories' },
  { rotulo: 'Relógios', endereco: '/categoria/mens-watches' },
];

function classeDoLink({ isActive }: { isActive: boolean }) {
  return isActive ? `${estilos.link} ${estilos.ativo}` : estilos.link;
}

export function NavegacaoPrincipal() {
  return (
    <nav className={estilos.navegacao} aria-label="Principal">
      <ul className={estilos.lista}>
        {LINKS.map((link) => (
          <li key={link.endereco}>
            <NavLink to={link.endereco} className={classeDoLink}>
              {link.rotulo}
            </NavLink>
          </li>
        ))}
      </ul>
      <NavLink to="/offline" className={({ isActive }) => `${classeDoLink({ isActive })} ${estilos.offline}`}>
        Disponível offline
      </NavLink>
    </nav>
  );
}
