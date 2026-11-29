import type { Sismo } from "../api";
import {
  distanciaKm,
  formatarHorario,
  formatarMagnitude,
  formatarQuilometros,
  formatarTempoDecorrido,
  separarLocal,
} from "../formatacao";
import type { Centro } from "./MapaSismos";

interface Propriedades {
  sismos: Sismo[];
  centro: Centro | null;
  agora: number;
}

function ItemSismo({ sismo, centro, agora }: { sismo: Sismo; centro: Centro | null; agora: number }) {
  const { lugar, referencia } = separarLocal(sismo.local);
  const detalhes = [
    referencia,
    `${formatarQuilometros(sismo.profundidadeKm)} de profundidade`,
    centro && `a ${formatarQuilometros(distanciaKm(centro, sismo))} de ${centro.nome}`,
  ].filter(Boolean);

  return (
    <li className="sismos-item">
      <span className="sismos-magnitude">
        <span className="sismos-somente-leitor">Magnitude </span>
        <span aria-hidden="true">{formatarMagnitude(sismo.magnitude)}</span>
        <span className="sismos-somente-leitor">{formatarMagnitude(sismo.magnitude).slice(2)}</span>
      </span>
      <span className="sismos-local">
        <a href={sismo.endereco} target="_blank" rel="noreferrer">
          {lugar}
          <span className="sismos-somente-leitor"> (abre o USGS em nova aba)</span>
        </a>
        <span className="sismos-detalhe">{detalhes.join(" · ")}</span>
      </span>
      <time className="sismos-quando" dateTime={sismo.ocorridoEm} title={formatarHorario(sismo.ocorridoEm)}>
        {formatarTempoDecorrido(sismo.ocorridoEm, agora)}
      </time>
    </li>
  );
}

export function ListaSismos({ sismos, centro, agora }: Propriedades) {
  if (sismos.length === 0) {
    return <p className="sismos-vazio">Nenhum sismo registrado com esse filtro.</p>;
  }

  return (
    <ol className="sismos-lista">
      {sismos.map((sismo) => (
        <ItemSismo key={sismo.id} sismo={sismo} centro={centro} agora={agora} />
      ))}
    </ol>
  );
}
