export interface Sismo {
  id: string;
  magnitude: number | null;
  local: string;
  latitude: number;
  longitude: number;
  profundidadeKm: number;
  ocorridoEm: string;
  significancia: number;
  alerta: "verde" | "amarelo" | "laranja" | "vermelho" | null;
  endereco: string;
}

export interface RespostaSismos {
  atualizadoEm: string;
  total: number;
  sismos: Sismo[];
}

export type Magnitude = "todos" | "1.0" | "2.5" | "4.5" | "significativos";
export type Janela = "hora" | "dia" | "semana" | "mes";

export interface Filtro {
  magnitude: Magnitude;
  janela: Janela;
}

const tempoLimiteMs = 10_000;

/** The front talks only to its own slice's service, never to the USGS directly. */
export async function buscarSismos(filtro: Filtro, sinal: AbortSignal): Promise<RespostaSismos> {
  const consulta = new URLSearchParams({ magnitude: filtro.magnitude, janela: filtro.janela });
  const resposta = await fetch(`/api/sismos?${consulta}`, {
    signal: AbortSignal.any([sinal, AbortSignal.timeout(tempoLimiteMs)]),
  });

  if (!resposta.ok) {
    throw new Error(`o servico de sismos respondeu ${resposta.status}`);
  }
  return resposta.json();
}
