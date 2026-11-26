import { useMemo } from 'react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis, type TooltipProps } from 'recharts';
import type { Sismo } from '../../api/tipos';
import type { Janela } from '../../api/usgs';
import { usePreferencias } from '../../store/PreferenciasContext';
import { formatarContagem, formatarHora, type Fuso } from '../../utils/formato';
import { formatarMagnitude } from '../../utils/magnitude';
import { agruparPorTempo, type Balde } from './agrupamento';
import estilos from './Histograma.module.css';

/* A single neutral series: magnitude colors are reserved for magnitude
   and, as a categorical set, two of them are too close to stack safely. */
const COR_BARRA = '#8FA3AE';
const COR_GRADE = '#243744';
const COR_TEXTO_EIXO = '#8FA3AE';
const LARGURA_MAXIMA_BARRA = 24;

interface Props {
  sismos: readonly Sismo[];
  janela: Janela;
  /** Recomputed when the feed changes, not every second. */
  referenciaTempo: number;
}

function DicaHistograma({ active, payload, fuso }: TooltipProps<number, string> & { fuso: Fuso }) {
  const balde = payload?.[0]?.payload as Balde | undefined;
  if (!active || !balde) return null;

  return (
    <div className={estilos.dica}>
      <strong className="numerico">{formatarContagem(balde.total, 'evento', 'eventos')}</strong>
      <span className="numerico">
        {formatarHora(balde.inicio, fuso)} – {formatarHora(balde.fim, fuso)}
      </span>
      {balde.maiorMagnitude !== null && (
        <span className="numerico">maior: M {formatarMagnitude(balde.maiorMagnitude)}</span>
      )}
    </div>
  );
}

export default function Histograma({ sismos, janela, referenciaTempo }: Props) {
  const { fuso } = usePreferencias();
  const baldes = useMemo(
    () => agruparPorTempo(sismos, janela, referenciaTempo),
    [sismos, janela, referenciaTempo],
  );
  const pico = baldes.reduce((maximo, balde) => Math.max(maximo, balde.total), 0);

  return (
    <figure className={estilos.figura}>
      <figcaption className={estilos.legenda}>
        Eventos por intervalo · pico de {formatarContagem(pico, 'evento', 'eventos')}
      </figcaption>
      <div className={estilos.grafico} aria-hidden="true">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={baldes} barCategoryGap={2} margin={{ top: 4, right: 4, bottom: 0, left: -24 }}>
            <CartesianGrid vertical={false} stroke={COR_GRADE} strokeWidth={1} />
            <XAxis
              dataKey="inicio"
              tickFormatter={(instante: number) => formatarHora(instante, fuso)}
              tick={{ fill: COR_TEXTO_EIXO, fontSize: 11 }}
              axisLine={{ stroke: COR_GRADE }}
              tickLine={false}
              minTickGap={24}
            />
            <YAxis
              allowDecimals={false}
              tick={{ fill: COR_TEXTO_EIXO, fontSize: 11 }}
              axisLine={false}
              tickLine={false}
              width={48}
            />
            <Tooltip
              cursor={{ fill: 'rgba(143, 163, 174, 0.08)' }}
              content={<DicaHistograma fuso={fuso} />}
              isAnimationActive={false}
            />
            <Bar
              dataKey="total"
              fill={COR_BARRA}
              radius={[4, 4, 0, 0]}
              maxBarSize={LARGURA_MAXIMA_BARRA}
              isAnimationActive={false}
            />
          </BarChart>
        </ResponsiveContainer>
      </div>
    </figure>
  );
}
