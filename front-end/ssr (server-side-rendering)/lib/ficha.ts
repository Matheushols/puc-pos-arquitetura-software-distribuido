import type { FichaObra } from "@/tipos/dominio";

export interface LinhaFicha {
  rotulo: string;
  valor: string;
}

// Label order matches the MPA project, so both detail pages read the same way.
export function linhasFicha(ficha: FichaObra): LinhaFicha[] {
  const candidatas: [string, string | null][] = [
    ["Artista", ficha.artistaCompleto ?? ficha.artista],
    ["Data", ficha.data],
    ["Origem", ficha.origem],
    ["Técnica", ficha.tecnica],
    ["Dimensões", ficha.dimensoes],
    ["Classificação", ficha.classificacao],
    ["Estilo", ficha.estilo],
    ["Departamento", ficha.departamento],
    ["Crédito", ficha.credito],
    ["Direitos", ficha.estaEmDominioPublico ? "Domínio público" : null],
  ];

  return candidatas
    .filter((linha): linha is [string, string] => linha[1] !== null)
    .map(([rotulo, valor]) => ({ rotulo, valor }));
}
