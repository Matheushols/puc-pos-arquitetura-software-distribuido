import Link from "next/link";
import { Suspense } from "react";

import ListaMenu from "@/componentes/ListaMenu";
import MenuPrincipal from "@/componentes/MenuPrincipal";
import { NOME_APLICACAO } from "@/lib/site";

import estilos from "./Cabecalho.module.css";

export default function Cabecalho() {
  return (
    <header className={estilos.cabecalho}>
      <div className={`container ${estilos.interno}`}>
        <Link className={estilos.marca} href="/">
          {NOME_APLICACAO}
        </Link>
        {/*
          On a dynamic route such as /obras/[id] the selected segment is only
          known per request. The fallback keeps working links in the static
          shell; only the active marker waits for the request.
        */}
        <Suspense fallback={<ListaMenu segmentoAtivo={undefined} />}>
          <MenuPrincipal />
        </Suspense>
      </div>
    </header>
  );
}
