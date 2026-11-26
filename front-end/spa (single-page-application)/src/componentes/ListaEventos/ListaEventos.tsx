import { memo, useState } from 'react';
import { Link, useLocation } from 'react-router';
import type { Sismo } from '../../api/tipos';
import { useAgora } from '../../hooks/useAgora';
import { usePreferencias } from '../../store/PreferenciasContext';
import { formatarDataHora, formatarProfundidade, formatarRelativo } from '../../utils/formato';
import { Botao } from '../ui/Botao';
import { Esqueleto } from '../ui/Esqueleto';
import { SeloMagnitude } from '../ui/SeloMagnitude';
import estilos from './ListaEventos.module.css';

/* Rendering is paged instead of virtualized: a week with every magnitude
   reaches a few thousand rows, and paging keeps it simple and accessible. */
const TAMANHO_PAGINA = 150;
const LINHAS_ESQUELETO = 8;
const INTERVALO_RELOGIO_MS = 15_000;

interface Props {
  sismos: readonly Sismo[];
  carregando: boolean;
  idSelecionado: string | undefined;
  novos: ReadonlySet<string>;
  emAlerta: ReadonlySet<string>;
  filtroAtivo: boolean;
  aoLimparFiltros: () => void;
}

function TabelaEsqueleto() {
  return (
    <div className={estilos.esqueleto} aria-busy="true" aria-label="Carregando eventos">
      {Array.from({ length: LINHAS_ESQUELETO }, (_, indice) => (
        <div key={indice} className={estilos.linhaEsqueleto}>
          <Esqueleto largura="2.75rem" altura="1.4rem" />
          <Esqueleto largura={`${45 + ((indice * 17) % 35)}%`} />
          <Esqueleto largura="3.5rem" />
          <Esqueleto largura="4rem" />
        </div>
      ))}
    </div>
  );
}

function EstadoVazio({ filtroAtivo, aoLimpar }: { filtroAtivo: boolean; aoLimpar: () => void }) {
  return (
    <div className={estilos.vazio}>
      <p>Nenhum evento corresponde aos filtros nesta janela.</p>
      {filtroAtivo ? (
        <>
          <p className={estilos.dica}>Reduza a magnitude mínima ou apague a busca por local.</p>
          <Botao variante="primario" onClick={aoLimpar}>
            Limpar filtros
          </Botao>
        </>
      ) : (
        <p className={estilos.dica}>Experimente ampliar a janela temporal.</p>
      )}
    </div>
  );
}

interface PropsLinha {
  sismo: Sismo;
  agora: number;
  busca: string;
  selecionado: boolean;
  novo: boolean;
  emAlerta: boolean;
}

const LinhaEvento = memo(function LinhaEvento({ sismo, agora, busca, selecionado, novo, emAlerta }: PropsLinha) {
  const { fuso, unidade } = usePreferencias();
  const classes = [estilos.linha, selecionado && estilos.selecionada, novo && estilos.nova]
    .filter(Boolean)
    .join(' ');

  return (
    <tr className={classes} aria-current={selecionado ? 'true' : undefined}>
      <td className={estilos.celulaMagnitude}>
        <SeloMagnitude magnitude={sismo.magnitude} />
      </td>
      <th scope="row" className={estilos.celulaLocal}>
        {/* Keeping the query string preserves the filters across navigation. */}
        <Link to={{ pathname: `/evento/${sismo.id}`, search: busca }} className={estilos.link}>
          {sismo.local}
        </Link>
        {emAlerta && <span className={estilos.marcaAlerta}>acima do seu limiar</span>}
        {!sismo.revisado && <span className={estilos.marcaAutomatico}>automático</span>}
      </th>
      <td className={`${estilos.celulaNumero} numerico`}>{formatarProfundidade(sismo.profundidadeKm, unidade)}</td>
      <td className={`${estilos.celulaNumero} numerico`}>
        <time dateTime={new Date(sismo.horario).toISOString()} title={formatarDataHora(sismo.horario, fuso)}>
          {formatarRelativo(sismo.horario, agora)}
        </time>
      </td>
    </tr>
  );
});

export function ListaEventos(props: Props) {
  const { sismos, carregando, idSelecionado, novos, emAlerta, filtroAtivo, aoLimparFiltros } = props;
  const { search } = useLocation();
  const agora = useAgora(INTERVALO_RELOGIO_MS);
  const [limite, definirLimite] = useState(TAMANHO_PAGINA);

  if (carregando) return <TabelaEsqueleto />;
  if (sismos.length === 0) return <EstadoVazio filtroAtivo={filtroAtivo} aoLimpar={aoLimparFiltros} />;

  const visiveis = sismos.slice(0, limite);
  const restantes = sismos.length - visiveis.length;

  return (
    <div className={estilos.contenedor}>
      <table className={estilos.tabela}>
        <caption className="somente-leitor">
          Eventos sísmicos, do mais recente ao mais antigo. Esta tabela contém toda a informação do mapa.
        </caption>
        <thead>
          <tr>
            <th scope="col" className={estilos.celulaMagnitude}>Mag.</th>
            <th scope="col">Local</th>
            <th scope="col" className={estilos.celulaNumero}>Prof.</th>
            <th scope="col" className={estilos.celulaNumero}>Quando</th>
          </tr>
        </thead>
        <tbody>
          {visiveis.map((sismo) => (
            <LinhaEvento
              key={sismo.id}
              sismo={sismo}
              agora={agora}
              busca={search}
              selecionado={sismo.id === idSelecionado}
              novo={novos.has(sismo.id)}
              emAlerta={emAlerta.has(sismo.id)}
            />
          ))}
        </tbody>
      </table>
      {restantes > 0 && (
        <div className={estilos.mais}>
          <Botao onClick={() => definirLimite((atual) => atual + TAMANHO_PAGINA)}>
            Mostrar mais {Math.min(restantes, TAMANHO_PAGINA)} de {restantes}
          </Botao>
        </div>
      )}
    </div>
  );
}
