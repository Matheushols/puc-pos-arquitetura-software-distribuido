"use client";

/*
 * Client component: it keeps a preference and reacts to clicks. The grid itself
 * stays a server component, passed in as children: only these two buttons are
 * hydrated, not the twelve artworks.
 *
 * useSyncExternalStore renders the default on the server and during hydration,
 * then switches to the stored value, so the HTML never mismatches.
 */

import { useSyncExternalStore, type ReactNode } from "react";

import { assinarDensidade, DENSIDADE_PADRAO, gravarDensidade, lerDensidade, type Densidade } from "@/lib/densidade";

import estilos from "./AlternadorDensidade.module.css";

const OPCOES: { valor: Densidade; rotulo: string }[] = [
  { valor: "confortavel", rotulo: "Confortável" },
  { valor: "compacta", rotulo: "Compacta" },
];

export default function AlternadorDensidade({ children }: { children: ReactNode }) {
  const densidade = useSyncExternalStore(assinarDensidade, lerDensidade, () => DENSIDADE_PADRAO);

  return (
    <div data-densidade={densidade}>
      <div className={estilos.controles} role="group" aria-label="Densidade da grade" data-somente-script>
        {OPCOES.map((opcao) => (
          <button
            key={opcao.valor}
            type="button"
            className={estilos.opcao}
            aria-pressed={densidade === opcao.valor}
            onClick={() => gravarDensidade(opcao.valor)}
          >
            {opcao.rotulo}
          </button>
        ))}
      </div>
      {children}
    </div>
  );
}
