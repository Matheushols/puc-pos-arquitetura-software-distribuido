import { useAgora } from '../../hooks/useAgora';
import { usePreferencias } from '../../store/PreferenciasContext';
import { formatarHora, formatarRelativo } from '../../utils/formato';
import estilos from './IndicadorAoVivo.module.css';

interface Props {
  /** Instant of the last successful fetch, 0 while nothing arrived yet. */
  atualizadoEm: number;
  /** USGS generation instant; a change means new data, which triggers the pulse. */
  geradoEm: number | undefined;
  buscando: boolean;
  falhou: boolean;
}

export function IndicadorAoVivo({ atualizadoEm, geradoEm, buscando, falhou }: Props) {
  const agora = useAgora();
  const { fuso } = usePreferencias();

  if (atualizadoEm === 0) {
    return <span className={estilos.indicador}>conectando ao feed…</span>;
  }

  const estado = falhou ? estilos.offline : estilos.vivo;
  const texto = falhou
    ? `sem resposta · último dado às ${formatarHora(atualizadoEm, fuso)}`
    : `ao vivo · atualizado ${formatarRelativo(atualizadoEm, agora)}`;

  return (
    <span className={`${estilos.indicador} numerico`} aria-busy={buscando}>
      {/* Remounting the dot on each generation restarts the pulse animation. */}
      <span key={geradoEm} className={`${estilos.ponto} ${estado}`} aria-hidden="true" />
      {texto}
    </span>
  );
}
