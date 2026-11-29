export type Alerta = "verde" | "amarelo" | "laranja" | "vermelho";

export interface Sismo {
  id: string;
  magnitude: number | null;
  local: string;
  latitude: number;
  longitude: number;
  profundidadeKm: number;
  ocorridoEm: string;
  significancia: number;
  alerta: Alerta | null;
  endereco: string;
}

export interface RespostaSismos {
  atualizadoEm: string;
  magnitude: string;
  janela: string;
  total: number;
  sismos: Sismo[];
}

/** Only the fields of the USGS GeoJSON feed this service reads. */
export interface FeedUsgs {
  metadata: { generated: number };
  features: Array<{
    id: string;
    properties: {
      mag: number | null;
      place: string | null;
      time: number;
      sig: number;
      alert: string | null;
      url: string;
    };
    geometry: { coordinates: [number, number, number] };
  }>;
}
