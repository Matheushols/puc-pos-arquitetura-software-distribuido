import type { ReactNode } from 'react';
import estilos from './Faixa.module.css';

interface Props {
  tom?: 'aviso' | 'info';
  children: ReactNode;
}

/** Discreet inline notice. It never replaces content, it sits on top of it. */
export function Faixa({ tom = 'aviso', children }: Props) {
  return (
    <div className={`${estilos.faixa} ${estilos[tom]}`} role="status">
      {children}
    </div>
  );
}
