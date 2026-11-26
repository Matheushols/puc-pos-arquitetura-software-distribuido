import { faixaDe, formatarMagnitude, rotuloFaixa } from '../../utils/magnitude';
import estilos from './SeloMagnitude.module.css';

interface Props {
  magnitude: number | null;
  tamanho?: 'normal' | 'grande';
}

function descreverMagnitude(magnitude: number | null): string {
  if (magnitude === null) return 'magnitude não informada';
  return `magnitude ${formatarMagnitude(magnitude)}, ${rotuloFaixa(magnitude)}`;
}

/** Color is never alone: the number is always shown and the band is spoken. */
export function SeloMagnitude({ magnitude, tamanho = 'normal' }: Props) {
  const descricao = descreverMagnitude(magnitude);

  return (
    <span
      className={`${estilos.selo} ${estilos[faixaDe(magnitude)]} ${estilos[tamanho]} numerico`}
      aria-label={descricao}
    >
      <span aria-hidden="true">{formatarMagnitude(magnitude)}</span>
    </span>
  );
}
