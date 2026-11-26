import { useEffect, useId, useRef, useState } from 'react';
import type { Janela } from '../../api/usgs';
import type { Filtros } from '../../utils/filtro';
import { MAGNITUDE_MAXIMA, MAGNITUDE_MINIMA, formatarMagnitude } from '../../utils/magnitude';
import estilos from './FiltroBarra.module.css';

const ATRASO_BUSCA_MS = 250;

const OPCOES_JANELA: readonly { valor: Janela; rotulo: string }[] = [
  { valor: 'hora', rotulo: 'Última hora' },
  { valor: 'dia', rotulo: 'Últimas 24 h' },
  { valor: 'semana', rotulo: 'Últimos 7 dias' },
];

interface Props {
  filtros: Filtros;
  aoMudar: (mudanca: Partial<Filtros>) => void;
}

/** Local echo of the search text, written to the URL after a short pause. */
function useBuscaAdiada(valorUrl: string, aoConfirmar: (valor: string) => void) {
  const [texto, definirTexto] = useState(valorUrl);
  // Kept in a ref so a new callback identity does not restart the timer.
  const confirmar = useRef(aoConfirmar);
  confirmar.current = aoConfirmar;

  // Back/forward navigation changes the URL from outside: follow it.
  useEffect(() => definirTexto(valorUrl), [valorUrl]);

  useEffect(() => {
    if (texto === valorUrl) return;
    const temporizador = window.setTimeout(() => confirmar.current(texto), ATRASO_BUSCA_MS);
    return () => window.clearTimeout(temporizador);
  }, [texto, valorUrl]);

  return [texto, definirTexto] as const;
}

export function FiltroBarra({ filtros, aoMudar }: Props) {
  const id = useId();
  const [busca, definirBusca] = useBuscaAdiada(filtros.busca, (valor) => aoMudar({ busca: valor }));

  return (
    <form className={estilos.barra} role="search" aria-label="Filtros" onSubmit={(e) => e.preventDefault()}>
      <div className={estilos.grupo}>
        <label htmlFor={`${id}-mag`} className={estilos.rotulo}>
          Magnitude mínima{' '}
          <output htmlFor={`${id}-mag`} className={`${estilos.valor} numerico`}>
            ≥ {formatarMagnitude(filtros.magnitudeMinima)}
          </output>
        </label>
        <input
          id={`${id}-mag`}
          type="range"
          min={MAGNITUDE_MINIMA}
          max={MAGNITUDE_MAXIMA}
          step={0.1}
          value={filtros.magnitudeMinima}
          onChange={(e) => aoMudar({ magnitudeMinima: Number(e.target.value) })}
          className={estilos.deslizante}
        />
      </div>

      <fieldset className={estilos.grupo}>
        <legend className={estilos.rotulo}>Janela</legend>
        {OPCOES_JANELA.map((opcao) => (
          <label key={opcao.valor} className={estilos.opcao}>
            <input
              type="radio"
              name={`${id}-janela`}
              value={opcao.valor}
              checked={filtros.janela === opcao.valor}
              onChange={() => aoMudar({ janela: opcao.valor })}
            />
            {opcao.rotulo}
          </label>
        ))}
      </fieldset>

      <div className={estilos.grupo}>
        <label htmlFor={`${id}-busca`} className={estilos.rotulo}>
          Local
        </label>
        <input
          id={`${id}-busca`}
          type="search"
          placeholder="ex.: Chile, Alaska"
          autoComplete="off"
          value={busca}
          onChange={(e) => definirBusca(e.target.value)}
          className={estilos.campo}
        />
      </div>

      <label className={estilos.opcao}>
        <input
          type="checkbox"
          checked={filtros.somenteComAlerta}
          onChange={(e) => aoMudar({ somenteComAlerta: e.target.checked })}
        />
        Só com alerta PAGER emitido
      </label>
    </form>
  );
}
