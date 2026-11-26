import type { ColecaoUsgs, FeatureUsgs, FeedSismos, Sismo } from './tipos';

const BASE_FEED = 'https://earthquake.usgs.gov/earthquakes/feed/v1.0';

export type Janela = 'hora' | 'dia' | 'semana';

const PERIODO_POR_JANELA: Record<Janela, string> = {
  hora: 'hour',
  dia: 'day',
  semana: 'week',
};

/** USGS event ids are short alphanumeric codes, e.g. "us7000abcd". */
const FORMATO_ID_EVENTO = /^[a-z0-9]{2,32}$/i;

export class ErroFeed extends Error {
  readonly status: number | null;

  constructor(mensagem: string, status: number | null = null) {
    super(mensagem);
    this.name = 'ErroFeed';
    this.status = status;
  }
}

export function idEventoValido(id: string): boolean {
  return FORMATO_ID_EVENTO.test(id);
}

/**
 * The "all" feed is used so magnitude filtering happens on the client:
 * moving the slider never triggers a new request.
 */
export function urlFeedResumo(janela: Janela): string {
  return `${BASE_FEED}/summary/all_${PERIODO_POR_JANELA[janela]}.geojson`;
}

/** Fallback for deep links, when no feed item has handed us `properties.detail`. */
export function urlDetalhePadrao(id: string): string {
  return `${BASE_FEED}/detail/${encodeURIComponent(id)}.geojson`;
}

export function normalizarFeature(feature: FeatureUsgs): Sismo {
  const p = feature.properties;
  const [longitude, latitude, profundidadeKm] = feature.geometry.coordinates;

  return {
    id: feature.id,
    titulo: p.title,
    magnitude: p.mag,
    tipoMagnitude: p.magType,
    local: p.place ?? 'Local não informado',
    horario: p.time,
    atualizado: p.updated,
    longitude,
    latitude,
    profundidadeKm,
    significancia: p.sig,
    alerta: p.alert,
    tsunami: p.tsunami === 1,
    revisado: p.status === 'reviewed',
    sentidoPor: p.felt,
    intensidadePercebida: p.cdi,
    intensidadeInstrumental: p.mmi,
    rede: p.net ?? null,
    estacoes: p.nst ?? null,
    lacunaAzimutal: p.gap ?? null,
    urlUsgs: p.url,
    urlDetalhe: p.detail ?? null,
  };
}

export function normalizarColecao(colecao: ColecaoUsgs): FeedSismos {
  return {
    geradoEm: colecao.metadata.generated,
    sismos: colecao.features.map(normalizarFeature),
  };
}

async function buscarJson<T>(url: string, signal?: AbortSignal): Promise<T> {
  let resposta: Response;
  try {
    resposta = await fetch(url, { signal });
  } catch (erro) {
    if (erro instanceof DOMException && erro.name === 'AbortError') throw erro;
    throw new ErroFeed('O feed do USGS não respondeu.');
  }

  if (!resposta.ok) {
    throw new ErroFeed(`O feed do USGS respondeu com status ${resposta.status}.`, resposta.status);
  }
  return (await resposta.json()) as T;
}

export async function buscarFeed(janela: Janela, signal?: AbortSignal): Promise<FeedSismos> {
  const colecao = await buscarJson<ColecaoUsgs>(urlFeedResumo(janela), signal);
  return normalizarColecao(colecao);
}

export async function buscarEvento(url: string, signal?: AbortSignal): Promise<Sismo> {
  const feature = await buscarJson<FeatureUsgs>(url, signal);
  return normalizarFeature(feature);
}
