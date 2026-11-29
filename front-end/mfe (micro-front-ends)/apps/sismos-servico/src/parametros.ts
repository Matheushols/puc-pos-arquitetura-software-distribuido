const magnitudes = {
  todos: "all",
  "1.0": "1.0",
  "2.5": "2.5",
  "4.5": "4.5",
  significativos: "significant",
} as const;

const janelas = {
  hora: "hour",
  dia: "day",
  semana: "week",
  mes: "month",
} as const;

export type Magnitude = keyof typeof magnitudes;
export type Janela = keyof typeof janelas;

export interface Filtro {
  magnitude: Magnitude;
  janela: Janela;
}

export const filtroPadrao: Filtro = { magnitude: "2.5", janela: "dia" };

function ehMagnitude(valor: unknown): valor is Magnitude {
  return typeof valor === "string" && Object.hasOwn(magnitudes, valor);
}

function ehJanela(valor: unknown): valor is Janela {
  return typeof valor === "string" && Object.hasOwn(janelas, valor);
}

export class ParametroInvalido extends Error {}

/** Absent parameters fall back to the default; present but unknown ones are rejected. */
export function lerFiltro(consulta: Record<string, unknown>): Filtro {
  const { magnitude = filtroPadrao.magnitude, janela = filtroPadrao.janela } = consulta;

  if (!ehMagnitude(magnitude)) {
    throw new ParametroInvalido(`magnitude deve ser uma de: ${Object.keys(magnitudes).join(", ")}`);
  }
  if (!ehJanela(janela)) {
    throw new ParametroInvalido(`janela deve ser uma de: ${Object.keys(janelas).join(", ")}`);
  }

  return { magnitude, janela };
}

export function nomeDoFeed({ magnitude, janela }: Filtro): string {
  return `${magnitudes[magnitude]}_${janelas[janela]}`;
}
