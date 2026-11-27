import Link from "next/link";

import type { FiltrosBusca } from "@/tipos/dominio";

import estilos from "./FiltrosAplicados.module.css";

export default function FiltrosAplicados({ filtros }: { filtros: FiltrosBusca }) {
  return (
    <ul className={estilos.filtros} role="list" aria-label="Filtros aplicados">
      {filtros.termo !== "" && <li className={estilos.item}>Termo: {filtros.termo}</li>}
      {filtros.departamento !== null && <li className={estilos.item}>Departamento: {filtros.departamento}</li>}
      <li>
        <Link href="/obras">Limpar filtros</Link>
      </li>
    </ul>
  );
}
