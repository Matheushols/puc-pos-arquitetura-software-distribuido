import type { Metadata } from "next";
import { Suspense } from "react";

import ConteudoInicio from "@/componentes/ConteudoInicio";
import EsqueletoGrade from "@/componentes/esqueletos/EsqueletoGrade";
import { buscarDestaqueDoDia } from "@/lib/destaque";
import { metadadosInicio } from "@/lib/metadados";

export async function generateMetadata(): Promise<Metadata> {
  return metadadosInicio(await buscarDestaqueDoDia());
}

export default function Inicio() {
  return (
    <>
      <h1 className="visually-hidden">Acervo do Art Institute of Chicago</h1>
      <Suspense fallback={<EsqueletoGrade rotulo="Carregando acervo" />}>
        <ConteudoInicio />
      </Suspense>
    </>
  );
}
