import { Suspense } from "react";

import ListagemObras from "@/componentes/ListagemObras";

import estilos from "./page.module.css";

const PRIMEIRA_PAGINA = { termo: "", departamento: null, pagina: 1 };

export default function PaginaObras() {
  return (
    <section className={`container ${estilos.secao}`}>
      <Suspense fallback={<p>Carregando obras…</p>}>
        <ListagemObras filtros={PRIMEIRA_PAGINA} titulo="Obras" />
      </Suspense>
    </section>
  );
}
