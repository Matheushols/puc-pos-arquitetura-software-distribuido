import type { Metadata } from "next";
import { Suspense } from "react";

import EsqueletoFicha from "@/componentes/esqueletos/EsqueletoFicha";
import FichaCompleta from "@/componentes/FichaCompleta";
import { buscarFichaPorSegmento } from "@/lib/artic";
import { metadadosFicha, metadadosPagina } from "@/lib/metadados";

interface PropriedadesPaginaObra {
  params: Promise<{ id: string }>;
}

export async function generateMetadata({ params }: PropriedadesPaginaObra): Promise<Metadata> {
  const ficha = await buscarFichaPorSegmento((await params).id);

  if (ficha === null) {
    return metadadosPagina("Obra não encontrada", "A obra pedida não faz parte do acervo publicado.");
  }

  return metadadosFicha(ficha);
}

export default function PaginaObra({ params }: PropriedadesPaginaObra) {
  return (
    <Suspense fallback={<EsqueletoFicha />}>
      <FichaCompleta parametros={params} />
    </Suspense>
  );
}
