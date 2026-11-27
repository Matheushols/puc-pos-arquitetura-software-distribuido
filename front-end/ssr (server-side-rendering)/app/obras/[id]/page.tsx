import { Suspense } from "react";

import FichaCompleta from "@/componentes/FichaCompleta";

export default function PaginaObra({ params }: { params: Promise<{ id: string }> }) {
  return (
    <Suspense fallback={<p className="container">Carregando obra…</p>}>
      <FichaCompleta parametros={params} />
    </Suspense>
  );
}
