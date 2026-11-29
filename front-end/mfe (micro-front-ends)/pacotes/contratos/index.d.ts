/**
 * Rules of the bus:
 * 1. Whoever dispatches does not know who listens, or whether anyone does.
 * 2. Payloads are serializable data, never functions or object references.
 * 3. A slice that stops listening never breaks the one that dispatches.
 */

/** The Clima slice chose a place; anyone interested may use it. */
export interface LocalidadeAlterada {
  nome: string;
  latitude: number;
  longitude: number;
}

export interface MapaDeEventos {
  "mirante:clima:localidade-alterada": LocalidadeAlterada;
}

export type NomeDoEvento = keyof MapaDeEventos;

export declare const eventos: Readonly<{
  localidadeAlterada: "mirante:clima:localidade-alterada";
}>;

export declare const nomesDosEventos: readonly NomeDoEvento[];

declare global {
  // Typed window.addEventListener / dispatchEvent for every event in the contract.
  interface WindowEventMap {
    "mirante:clima:localidade-alterada": CustomEvent<LocalidadeAlterada>;
  }
}
