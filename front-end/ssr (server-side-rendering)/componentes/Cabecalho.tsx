import Link from "next/link";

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
        <MenuPrincipal />
      </div>
    </header>
  );
}
