import type { Metadata } from "next";
import { Suspense } from "react";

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
    <Suspense fallback={<p className="container">Carregando obra…</p>}>
      <FichaCompleta parametros={params} />
    </Suspense>
  );
}
