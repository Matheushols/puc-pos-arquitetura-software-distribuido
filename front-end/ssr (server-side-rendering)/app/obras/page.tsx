import type { Metadata } from "next";
import { Suspense } from "react";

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
    <Suspense fallback={<p className="container">Carregando obras…</p>}>
      <ListagemObras parametros={searchParams} />
    </Suspense>
  );
}
