import { useState } from 'react';
import { Link } from 'react-router';
import { contarUnidades } from '../carrinho/reducer';
import { useCarrinho } from '../hooks/useCarrinho';
import estilos from './IndicadorCarrinho.module.css';

export function IndicadorCarrinho() {
  const { itens } = useCarrinho();
  const unidades = contarUnidades(itens);
  const [unidadesAnteriores, setUnidadesAnteriores] = useState(unidades);
  const [pulsos, setPulsos] = useState(0);

  // The only motion in the app: the counter pulses once when something is
  // added, confirming the user's action. Removing items stays still.
  if (unidades !== unidadesAnteriores) {
    if (unidades > unidadesAnteriores) setPulsos(pulsos + 1);
    setUnidadesAnteriores(unidades);
  }

  return (
    <Link to="/carrinho" className={estilos.indicador}>
      <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" className={estilos.icone}>
        <path
          d="M3 4h2l2.4 10.2a1 1 0 0 0 1 .8h8.9a1 1 0 0 0 1-.8L20 8H6.2"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.8"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <circle cx="9" cy="19" r="1.5" fill="currentColor" />
        <circle cx="17" cy="19" r="1.5" fill="currentColor" />
      </svg>
      <span className="visualmente-oculto">Carrinho, </span>
      <span key={pulsos} className={pulsos > 0 ? `${estilos.contador} ${estilos.pulso}` : estilos.contador}>
        {unidades}
      </span>
      <span className="visualmente-oculto">{unidades === 1 ? ' item' : ' itens'}</span>
    </Link>
  );
}
