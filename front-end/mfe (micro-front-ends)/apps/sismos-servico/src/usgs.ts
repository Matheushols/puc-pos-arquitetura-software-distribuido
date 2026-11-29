import type { Alerta, FeedUsgs, RespostaSismos, Sismo } from "./tipos.js";
import { nomeDoFeed, type Filtro } from "./parametros.js";

const enderecoDosFeeds = "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary";
const tempoLimiteMs = 8000;

const alertas: Record<string, Alerta> = {
  green: "verde",
  yellow: "amarelo",
  orange: "laranja",
  red: "vermelho",
};

export class FalhaNaOrigem extends Error {
  constructor(
    mensagem: string,
    readonly esgotouTempo = false,
  ) {
    super(mensagem);
  }
}

async function baixarFeed(nome: string): Promise<FeedUsgs> {
  let resposta: Response;
  try {
    resposta = await fetch(`${enderecoDosFeeds}/${nome}.geojson`, {
      signal: AbortSignal.timeout(tempoLimiteMs),
    });
  } catch (erro) {
    const esgotouTempo = erro instanceof DOMException && erro.name === "TimeoutError";
    throw new FalhaNaOrigem("o USGS nao respondeu", esgotouTempo);
  }

  if (!resposta.ok) {
    throw new FalhaNaOrigem(`o USGS respondeu ${resposta.status}`);
  }
  return (await resposta.json()) as FeedUsgs;
}

function arredondar(valor: number): number {
  return Math.round(valor * 10) / 10;
}

function normalizarSismo(evento: FeedUsgs["features"][number]): Sismo {
  // GeoJSON orders coordinates as longitude, latitude, then depth in km.
  const [longitude, latitude, profundidadeKm] = evento.geometry.coordinates;
  const { mag, place, time, sig, alert, url } = evento.properties;

  return {
    id: evento.id,
    magnitude: typeof mag === "number" ? arredondar(mag) : null,
    local: place?.trim() || "Local nao informado",
    latitude,
    longitude,
    profundidadeKm: arredondar(profundidadeKm),
    ocorridoEm: new Date(time).toISOString(),
    significancia: sig,
    alerta: alert ? (alertas[alert] ?? null) : null,
    endereco: url,
  };
}

export async function buscarSismos(filtro: Filtro): Promise<RespostaSismos> {
  const feed = await baixarFeed(nomeDoFeed(filtro));
  const sismos = feed.features
    .map(normalizarSismo)
    .sort((a, b) => b.ocorridoEm.localeCompare(a.ocorridoEm));

  return {
    atualizadoEm: new Date(feed.metadata.generated).toISOString(),
    magnitude: filtro.magnitude,
    janela: filtro.janela,
    total: sismos.length,
    sismos,
  };
}
