import type { Sismo } from "../api";

export interface Centro {
  nome: string;
  latitude: number;
  longitude: number;
}

interface Propriedades {
  sismos: Sismo[];
  centro: Centro | null;
}

const meridianos = [-150, -120, -90, -60, -30, 0, 30, 60, 90, 120, 150];
const paralelos = [-60, -30, 0, 30, 60];

/** Shifts a longitude so the chosen center sits in the middle of the map. */
function projetarLongitude(longitude: number, centro: number): number {
  return ((((longitude - centro + 180) % 360) + 360) % 360) - 180;
}

function raioDoPonto(magnitude: number | null): number {
  return 0.8 + Math.max(magnitude ?? 0, 0) * 0.55;
}

export function MapaSismos({ sismos, centro }: Propriedades) {
  const longitudeCentral = centro?.longitude ?? 0;
  const descricao = centro
    ? `Mapa com ${sismos.length} sismos, centrado em ${centro.nome}.`
    : `Mapa com ${sismos.length} sismos, centrado no meridiano de Greenwich.`;

  return (
    <figure className="sismos-mapa">
      <svg viewBox="-180 -90 360 180" role="img" aria-label={descricao}>
        <rect x="-180" y="-90" width="360" height="180" className="sismos-mapa-fundo" />
        {meridianos.map((longitude) => (
          <line key={`m${longitude}`} x1={longitude} x2={longitude} y1="-90" y2="90" className="sismos-mapa-grade" />
        ))}
        {paralelos.map((latitude) => (
          <line
            key={`p${latitude}`}
            x1="-180"
            x2="180"
            y1={-latitude}
            y2={-latitude}
            className={latitude === 0 ? "sismos-mapa-equador" : "sismos-mapa-grade"}
          />
        ))}
        {sismos.map((sismo) => (
          <circle
            key={sismo.id}
            cx={projetarLongitude(sismo.longitude, longitudeCentral)}
            cy={-sismo.latitude}
            r={raioDoPonto(sismo.magnitude)}
            className="sismos-mapa-ponto"
          />
        ))}
        {centro && (
          <g className="sismos-mapa-centro" transform={`translate(0 ${-centro.latitude})`}>
            <line x1="-5" x2="5" y1="0" y2="0" />
            <line x1="0" x2="0" y1="-5" y2="5" />
          </g>
        )}
      </svg>
      <figcaption>
        {centro ? `Centrado em ${centro.nome}` : "Centrado em Greenwich"} · projeção equirretangular
      </figcaption>
    </figure>
  );
}
