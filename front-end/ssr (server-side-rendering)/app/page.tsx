import { Suspense } from "react";

import ConteudoInicio from "@/componentes/ConteudoInicio";

export default function Inicio() {
  return (
    <>
      <h1 className="visually-hidden">Acervo do Art Institute of Chicago</h1>
      <Suspense fallback={<p className="container">Carregando acervo…</p>}>
        <ConteudoInicio />
      </Suspense>
    </>
  );
}
