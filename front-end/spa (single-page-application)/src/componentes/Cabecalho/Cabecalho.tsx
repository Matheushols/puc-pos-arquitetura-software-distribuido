import type { ReactNode } from 'react';
import { Link, NavLink } from 'react-router';
import estilos from './Cabecalho.module.css';

interface Props {
  /** Slot for the live indicator; only the panel has a feed to report on. */
  status?: ReactNode;
}

export function Cabecalho({ status }: Props) {
  return (
    <header className={estilos.cabecalho}>
      <Link to="/" className={estilos.marca}>
        <svg viewBox="0 0 32 32" width="20" height="20" aria-hidden="true">
          <circle cx="16" cy="16" r="11" fill="none" stroke="#4BA3C7" strokeWidth="2" opacity=".45" />
          <circle cx="16" cy="16" r="6.5" fill="none" stroke="#4BA3C7" strokeWidth="2" opacity=".75" />
          <circle cx="16" cy="16" r="2.5" fill="#E07A3C" />
        </svg>
        Epicentro
      </Link>
      <div className={estilos.status}>{status}</div>
      <nav aria-label="Principal" className={estilos.navegacao}>
        <NavLink to="/" end className={({ isActive }) => (isActive ? estilos.ativo : undefined)}>
          Painel
        </NavLink>
        <NavLink to="/sobre" className={({ isActive }) => (isActive ? estilos.ativo : undefined)}>
          Sobre
        </NavLink>
      </nav>
    </header>
  );
}
