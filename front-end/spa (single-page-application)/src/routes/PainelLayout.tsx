import { lazy, Suspense, useMemo, useState } from 'react';
import { Outlet, useParams } from 'react-router';
import type { Sismo } from '../api/tipos';
import { Cabecalho } from '../componentes/Cabecalho/Cabecalho';
import { FiltroBarra } from '../componentes/FiltroBarra/FiltroBarra';
import { IndicadorAoVivo } from '../componentes/IndicadorAoVivo/IndicadorAoVivo';
import { ListaEventos } from '../componentes/ListaEventos/ListaEventos';
import { Preferencias } from '../componentes/Preferencias/Preferencias';
import { Faixa } from '../componentes/ui/Faixa';
import { useAlertasUsuario } from '../hooks/useAlertasUsuario';
import { useFiltrosUrl } from '../hooks/useFiltrosUrl';
import { useNovidades } from '../hooks/useNovidades';
import { useSismos } from '../hooks/useSismos';
import { usePreferencias } from '../store/PreferenciasContext';
import { filtrarSismos, filtrosAtivos } from '../utils/filtro';
import { formatarContagem, formatarHora } from '../utils/formato';
import { formatarMagnitude } from '../utils/magnitude';
import estilos from './PainelLayout.module.css';

/* Heavy, non-critical pieces are split into their own chunks so the table
   can paint before MapLibre and Recharts finish downloading. */
const Mapa = lazy(() => import('../componentes/Mapa/Mapa'));
const Histograma = lazy(() => import('../componentes/Histograma/Histograma'));

const NENHUM_SISMO: readonly Sismo[] = [];

const DESCRICAO_JANELA = { hora: 'última hora', dia: 'últimas 24 h', semana: 'últimos 7 dias' } as const;

/** Text for the polite live region: what arrived, and whether any of it crosses the user's threshold. */
function descreverChegada(sismos: readonly Sismo[], novos: ReadonlySet<string>, emAlerta: ReadonlySet<string>) {
  if (novos.size === 0) return '';
  const chegadaEmAlerta = sismos.find((sismo) => novos.has(sismo.id) && emAlerta.has(sismo.id));
  const resumo = formatarContagem(novos.size, 'novo evento', 'novos eventos');
  if (!chegadaEmAlerta) return resumo;
  return `${resumo}. Acima do seu limiar: M ${formatarMagnitude(chegadaEmAlerta.magnitude)}, ${chegadaEmAlerta.local}.`;
}

/**
 * Persistent layout: map, filters and list. Event details render in the
 * <Outlet>, so opening one swaps only the side panel and the map is never remounted.
 */
export default function PainelLayout() {
  const { id: idSelecionado } = useParams();
  const { fuso } = usePreferencias();
  const { filtros, atualizar, limpar } = useFiltrosUrl();
  const consulta = useSismos(filtros.janela);
  const [filtrosAbertos, definirFiltrosAbertos] = useState(false);

  const todos = consulta.data?.sismos ?? NENHUM_SISMO;
  // The slider fires on every movement; filtering must not redo work for unrelated renders.
  const visiveis = useMemo(() => filtrarSismos(todos, filtros), [todos, filtros]);
  const novos = useNovidades(consulta.data?.sismos, filtros.janela);
  const emAlerta = useAlertasUsuario(todos);
  const anuncio = descreverChegada(todos, novos, emAlerta);

  const falhou = consulta.isError;
  // Also true when the very first request failed: the skeleton stays under the error banner.
  const carregando = consulta.data === undefined;
  const comDetalhe = idSelecionado !== undefined;

  return (
    <div className={estilos.aplicacao}>
      <a href="#lista-eventos" className="pular-conteudo">
        Pular para a lista de eventos
      </a>
      <Cabecalho
        status={
          <IndicadorAoVivo
            atualizadoEm={consulta.dataUpdatedAt}
            geradoEm={consulta.data?.geradoEm}
            buscando={consulta.isFetching}
            falhou={falhou}
          />
        }
      />

      <div aria-live="polite" className="somente-leitor">
        {anuncio}
      </div>

      <div className={estilos.painel} data-com-detalhe={comDetalhe}>
        <aside className={estilos.filtros} data-aberto={filtrosAbertos}>
          <button
            type="button"
            className={estilos.alternarFiltros}
            aria-expanded={filtrosAbertos}
            onClick={() => definirFiltrosAbertos((aberto) => !aberto)}
          >
            Filtros e preferências
          </button>
          <div className={estilos.conteudoFiltros}>
            <FiltroBarra filtros={filtros} aoMudar={atualizar} />
            <Preferencias />
          </div>
        </aside>

        <section className={estilos.mapa} aria-label="Mapa">
          <Suspense fallback={<div className={estilos.mapaCarregando}>carregando mapa…</div>}>
            <Mapa sismos={visiveis} idSelecionado={idSelecionado} />
          </Suspense>
        </section>

        <section className={estilos.lista} id="lista-eventos" aria-labelledby="titulo-lista" tabIndex={-1}>
          {falhou && consulta.data && (
            <Faixa>
              O feed do USGS não respondeu. Exibindo o último dado recebido às{' '}
              {formatarHora(consulta.dataUpdatedAt, fuso)}; nova tentativa em instantes.
            </Faixa>
          )}
          {falhou && !consulta.data && (
            <Faixa>Não foi possível alcançar o feed do USGS. Verifique a conexão; o painel tenta de novo sozinho.</Faixa>
          )}
          <header className={estilos.resumo}>
            <h2 id="titulo-lista" className={`${estilos.tituloLista} numerico`}>
              {carregando ? 'Carregando eventos…' : formatarContagem(visiveis.length, 'evento', 'eventos')}
              <span className={estilos.periodo}> · {DESCRICAO_JANELA[filtros.janela]}</span>
            </h2>
          </header>
          {!carregando && (
            <Suspense fallback={null}>
              <Histograma
                sismos={visiveis}
                janela={filtros.janela}
                referenciaTempo={consulta.dataUpdatedAt}
              />
            </Suspense>
          )}
          <ListaEventos
            sismos={visiveis}
            carregando={carregando}
            idSelecionado={idSelecionado}
            novos={novos}
            emAlerta={emAlerta}
            filtroAtivo={filtrosAtivos(filtros)}
            aoLimparFiltros={limpar}
          />
        </section>

        <div className={estilos.detalhe}>
          <Outlet />
        </div>
      </div>
    </div>
  );
}
