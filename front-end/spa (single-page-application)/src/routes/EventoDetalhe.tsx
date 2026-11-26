import type { ReactNode } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import type { NivelAlerta, Sismo } from '../api/tipos';
import { ErroFeed, idEventoValido } from '../api/usgs';
import { Esqueleto } from '../componentes/ui/Esqueleto';
import { SeloMagnitude } from '../componentes/ui/SeloMagnitude';
import { ultrapassaLimiar } from '../hooks/useAlertasUsuario';
import { useEvento } from '../hooks/useEvento';
import { useTituloEFoco } from '../hooks/useTituloEFoco';
import { usePreferencias } from '../store/PreferenciasContext';
import { formatarCoordenadas, formatarDataHora, formatarProfundidade, formatarRelativo } from '../utils/formato';
import { rotuloFaixa } from '../utils/magnitude';
import estilos from './PainelLateral.module.css';

const NOME_ALERTA: Record<NivelAlerta, string> = {
  green: 'verde',
  yellow: 'amarelo',
  orange: 'laranja',
  red: 'vermelho',
};

function LinkFechar() {
  const { search } = useLocation();
  return (
    <Link to={{ pathname: '/', search }} className={estilos.fechar} aria-label="Fechar evento e voltar ao painel">
      ← Painel
    </Link>
  );
}

function Mensagem({ titulo, children }: { titulo: string; children: ReactNode }) {
  const referencia = useTituloEFoco<HTMLHeadingElement>(titulo);
  return (
    <div className={estilos.conteudo}>
      <LinkFechar />
      <h2 ref={referencia} tabIndex={-1} className={estilos.titulo}>
        {titulo}
      </h2>
      <p className={estilos.dica}>{children}</p>
    </div>
  );
}

function Item({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <div className={estilos.item}>
      <dt>{rotulo}</dt>
      <dd className="numerico">{children}</dd>
    </div>
  );
}

function valorOuTraco(valor: number | null, formatar: (n: number) => string = String): string {
  return valor === null ? '—' : formatar(valor);
}

function FichaEvento({ sismo }: { sismo: Sismo }) {
  const preferencias = usePreferencias();
  const { fuso, unidade } = preferencias;

  return (
    <>
      <div className={estilos.destaque}>
        <SeloMagnitude magnitude={sismo.magnitude} tamanho="grande" />
        <span className={estilos.legendaMagnitude}>
          magnitude {rotuloFaixa(sismo.magnitude)}
          {sismo.tipoMagnitude && ` · escala ${sismo.tipoMagnitude}`}
        </span>
      </div>

      {ultrapassaLimiar(sismo, preferencias) && (
        <p className={estilos.avisoLimiar}>Acima do seu limiar de alerta, em uma região monitorada.</p>
      )}
      {!sismo.revisado && (
        <p className={estilos.avisoAutomatico}>
          Localização automática: ainda não revisada por um sismólogo, os números podem mudar.
        </p>
      )}

      <dl className={estilos.ficha}>
        <Item rotulo="Horário">
          {formatarDataHora(sismo.horario, fuso)} <span className={estilos.suave}>({formatarRelativo(sismo.horario)})</span>
        </Item>
        <Item rotulo="Profundidade">{formatarProfundidade(sismo.profundidadeKm, unidade)}</Item>
        <Item rotulo="Coordenadas">{formatarCoordenadas(sismo.latitude, sismo.longitude)}</Item>
        <Item rotulo="Significância">{sismo.significancia} de 1000</Item>
        <Item rotulo="Alerta PAGER">{sismo.alerta ? NOME_ALERTA[sismo.alerta] : 'não emitido'}</Item>
        <Item rotulo="Tsunami">{sismo.tsunami ? 'há indicação; consulte o centro oficial' : 'sem indicação'}</Item>
        <Item rotulo="Relatos de percepção">{valorOuTraco(sismo.sentidoPor, (n) => `${n} pessoas`)}</Item>
        <Item rotulo="Intensidade percebida">{valorOuTraco(sismo.intensidadePercebida, (n) => n.toFixed(1))}</Item>
        <Item rotulo="Intensidade instrumental">{valorOuTraco(sismo.intensidadeInstrumental, (n) => n.toFixed(1))}</Item>
        <Item rotulo="Estações">{valorOuTraco(sismo.estacoes)}</Item>
        <Item rotulo="Rede">{sismo.rede?.toUpperCase() ?? '—'}</Item>
      </dl>

      <a href={sismo.urlUsgs} target="_blank" rel="noreferrer" className={estilos.externo}>
        Página do evento no USGS ↗
      </a>
    </>
  );
}

function FichaCarregando() {
  return (
    <div className={estilos.ficha} aria-busy="true" aria-label="Carregando evento">
      <Esqueleto largura="4.5rem" altura="2.4rem" />
      {Array.from({ length: 6 }, (_, indice) => (
        <Esqueleto key={indice} largura={`${55 + indice * 6}%`} />
      ))}
    </div>
  );
}

function Detalhe({ id }: { id: string }) {
  const consulta = useEvento(id);
  const sismo = consulta.data;
  const referencia = useTituloEFoco<HTMLHeadingElement>(sismo?.local ?? 'Evento', id);

  if (!sismo && consulta.error instanceof ErroFeed && consulta.error.status === 404) {
    return <Mensagem titulo="Evento não encontrado">O USGS não tem um evento com o código {id}. Ele pode ter sido removido ou fundido a outro.</Mensagem>;
  }
  if (!sismo && consulta.isError) {
    return <Mensagem titulo="Detalhe indisponível">Não foi possível carregar este evento agora. Tente de novo em instantes.</Mensagem>;
  }

  return (
    <article className={estilos.conteudo}>
      <LinkFechar />
      <h2 ref={referencia} tabIndex={-1} className={estilos.titulo}>
        {sismo?.local ?? 'Carregando evento…'}
      </h2>
      {sismo ? <FichaEvento sismo={sismo} /> : <FichaCarregando />}
    </article>
  );
}

/** Nested route /evento/:id. Only this panel renders; the layout around it stays mounted. */
export default function EventoDetalhe() {
  const { id = '' } = useParams();

  if (!idEventoValido(id)) {
    return <Mensagem titulo="Código de evento inválido">O endereço não traz um código de evento do USGS.</Mensagem>;
  }
  return <Detalhe id={id} />;
}
