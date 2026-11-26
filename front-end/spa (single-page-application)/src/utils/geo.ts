/** Bounding box as [west, south, east, north], the order MapLibre uses. */
export type Caixa = readonly [number, number, number, number];

export interface Regiao {
  id: string;
  nome: string;
  caixa: Caixa;
}

/** Curated regions the user can choose to monitor. */
export const REGIOES_DISPONIVEIS: readonly Regiao[] = [
  { id: 'america-sul', nome: 'América do Sul', caixa: [-82, -56, -34, 13] },
  { id: 'california', nome: 'Califórnia', caixa: [-125, 32, -114, 42] },
  { id: 'alasca', nome: 'Alasca', caixa: [-180, 51, -129, 72] },
  { id: 'japao', nome: 'Japão', caixa: [128, 30, 146, 46] },
  { id: 'indonesia', nome: 'Indonésia', caixa: [94, -11, 141, 6] },
  { id: 'mediterraneo', nome: 'Mediterrâneo', caixa: [-10, 30, 37, 47] },
];

export function regiaoPorId(id: string): Regiao | undefined {
  return REGIOES_DISPONIVEIS.find((regiao) => regiao.id === id);
}

/** Handles boxes that cross the antimeridian (west > east). */
export function contemPonto(caixa: Caixa, longitude: number, latitude: number): boolean {
  const [oeste, sul, leste, norte] = caixa;
  if (latitude < sul || latitude > norte) return false;
  return oeste <= leste
    ? longitude >= oeste && longitude <= leste
    : longitude >= oeste || longitude <= leste;
}

export function estaEmAlgumaRegiao(
  idsRegioes: readonly string[],
  longitude: number,
  latitude: number,
): boolean {
  return idsRegioes.some((id) => {
    const regiao = regiaoPorId(id);
    return regiao !== undefined && contemPonto(regiao.caixa, longitude, latitude);
  });
}
