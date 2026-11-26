import type { ButtonHTMLAttributes } from 'react';
import estilos from './Botao.module.css';

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  variante?: 'primario' | 'discreto';
}

export function Botao({ variante = 'discreto', className = '', type = 'button', ...resto }: Props) {
  return <button type={type} className={`${estilos.botao} ${estilos[variante]} ${className}`} {...resto} />;
}
