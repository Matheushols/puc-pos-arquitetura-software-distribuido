import { useId } from 'react';
import {
  alternarRegiao,
  definirFuso,
  definirLimiar,
  definirUnidade,
  restaurarPreferencias,
} from '../../store/acoes';
import { useDespacho, usePreferencias } from '../../store/PreferenciasContext';
import { REGIOES_DISPONIVEIS } from '../../utils/geo';
import { MAGNITUDE_MAXIMA, MAGNITUDE_MINIMA } from '../../utils/magnitude';
import { Botao } from '../ui/Botao';
import estilos from './Preferencias.module.css';

/** Every control here dispatches an action to the Flux store; nothing writes state directly. */
export function Preferencias() {
  const id = useId();
  const preferencias = usePreferencias();
  const despachar = useDespacho();

  return (
    <details className={estilos.preferencias}>
      <summary className={estilos.titulo}>Alertas e preferências</summary>

      <div className={estilos.corpo}>
        <label className={estilos.linha} htmlFor={`${id}-limiar`}>
          Alertar a partir de M
          <input
            id={`${id}-limiar`}
            type="number"
            min={MAGNITUDE_MINIMA}
            max={MAGNITUDE_MAXIMA}
            step={0.1}
            value={preferencias.limiarAlerta}
            onChange={(e) => {
              // An empty or partial field is not a threshold yet; wait for a number.
              if (e.target.value !== '' && e.target.validity.valid) {
                despachar(definirLimiar(e.target.valueAsNumber));
              }
            }}
            className={`${estilos.numero} numerico`}
          />
        </label>

        <fieldset className={estilos.grupo}>
          <legend className={estilos.legenda}>Regiões monitoradas</legend>
          {REGIOES_DISPONIVEIS.map((regiao) => (
            <label key={regiao.id} className={estilos.opcao}>
              <input
                type="checkbox"
                checked={preferencias.regioesMonitoradas.includes(regiao.id)}
                onChange={() => despachar(alternarRegiao(regiao.id))}
              />
              {regiao.nome}
            </label>
          ))}
        </fieldset>

        <label className={estilos.linha} htmlFor={`${id}-fuso`}>
          Horário
          <select
            id={`${id}-fuso`}
            value={preferencias.fuso}
            onChange={(e) => despachar(definirFuso(e.target.value === 'utc' ? 'utc' : 'local'))}
            className={estilos.selecao}
          >
            <option value="local">Fuso local</option>
            <option value="utc">UTC</option>
          </select>
        </label>

        <label className={estilos.linha} htmlFor={`${id}-unidade`}>
          Profundidade
          <select
            id={`${id}-unidade`}
            value={preferencias.unidade}
            onChange={(e) => despachar(definirUnidade(e.target.value === 'mi' ? 'mi' : 'km'))}
            className={estilos.selecao}
          >
            <option value="km">Quilômetros</option>
            <option value="mi">Milhas</option>
          </select>
        </label>

        <Botao onClick={() => despachar(restaurarPreferencias())}>Restaurar padrão</Botao>
      </div>
    </details>
  );
}
