import { Suspense } from "react";

import ListagemObras from "@/componentes/ListagemObras";
import type { ParametrosUrl } from "@/lib/filtros";

export default function PaginaObras({ searchParams }: { searchParams: Promise<ParametrosUrl> }) {
  return (
    <Suspense fallback={<p className="container">Carregando obras…</p>}>
      <ListagemObras parametros={searchParams} />
    </Suspense>
  );
}
