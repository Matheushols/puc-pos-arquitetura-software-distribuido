/*
 * Types for the USGS GeoJSON feeds, written by hand from the documentation.
 * Nullable and optional fields are marked as such: real data contains them.
 * https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php
 */

export type NivelAlerta = 'green' | 'yellow' | 'orange' | 'red';

export type StatusRevisao = 'automatic' | 'reviewed' | 'deleted';

export interface PropriedadesUsgs {
  mag: number | null;
  place: string | null;
  /** Epoch in milliseconds, UTC. */
  time: number;
  updated: number;
  url: string;
  detail?: string;
  felt: number | null;
  cdi: number | null;
  mmi: number | null;
  alert: NivelAlerta | null;
  status: StatusRevisao;
  tsunami: 0 | 1;
  sig: number;
  net?: string;
  magType: string | null;
  title: string;
  nst?: number | null;
  gap?: number | null;
  rms?: number | null;
}

export interface GeometriaUsgs {
  type: 'Point';
  /** [longitude, latitude, depth in km]. Longitude comes first. */
  coordinates: [number, number, number];
}

export interface FeatureUsgs {
  type: 'Feature';
  id: string;
  properties: PropriedadesUsgs;
  geometry: GeometriaUsgs;
}

export interface MetadadosUsgs {
  /** Epoch in milliseconds when the feed was generated. */
  generated: number;
  count: number;
  status: number;
  title?: string;
}

export interface ColecaoUsgs {
  type: 'FeatureCollection';
  metadata: MetadadosUsgs;
  features: FeatureUsgs[];
}

/** Domain object used by the whole application. */
export interface Sismo {
  id: string;
  titulo: string;
  magnitude: number | null;
  tipoMagnitude: string | null;
  local: string;
  horario: number;
  atualizado: number;
  longitude: number;
  latitude: number;
  profundidadeKm: number;
  significancia: number;
  alerta: NivelAlerta | null;
  tsunami: boolean;
  revisado: boolean;
  sentidoPor: number | null;
  intensidadePercebida: number | null;
  intensidadeInstrumental: number | null;
  rede: string | null;
  estacoes: number | null;
  lacunaAzimutal: number | null;
  urlUsgs: string;
  urlDetalhe: string | null;
}

export interface FeedSismos {
  geradoEm: number;
  sismos: Sismo[];
}
