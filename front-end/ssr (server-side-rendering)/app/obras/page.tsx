import type { Metadata } from "next";
import { Suspense } from "react";

import EsqueletoGrade from "@/componentes/esqueletos/EsqueletoGrade";
import ListagemObras from "@/componentes/ListagemObras";
import { buscarObras } from "@/lib/artic";
import { lerFiltros, tituloListagem, type ParametrosUrl } from "@/lib/filtros";
import { metadadosListagem } from "@/lib/metadados";

interface PropriedadesPaginaObras {
  searchParams: Promise<ParametrosUrl>;
}

export async function generateMetadata({ searchParams }: PropriedadesPaginaObras): Promise<Metadata> {
  const filtros = lerFiltros(await searchParams);

  return metadadosListagem(tituloListagem(filtros), await buscarObras(filtros));
}

export default function PaginaObras({ searchParams }: PropriedadesPaginaObras) {
  return (
    <Suspense fallback={<EsqueletoGrade />}>
      <ListagemObras parametros={searchParams} />
    </Suspense>
  );
}
