import CabecalhoSecao from "@/componentes/CabecalhoSecao";
import GradeObras from "@/componentes/GradeObras";
import { buscarObras } from "@/lib/artic";
import { formatarNumero } from "@/lib/texto";
import type { FiltrosBusca } from "@/tipos/dominio";

import estilos from "./ListagemObras.module.css";

function rotuloQuantidade(total: number): string {
  return `${formatarNumero(total)} ${total === 1 ? "obra" : "obras"}`;
}

export default async function ListagemObras({ filtros, titulo }: { filtros: FiltrosBusca; titulo: string }) {
  const resultado = await buscarObras(filtros);

  return (
    <>
      <CabecalhoSecao titulo={titulo} nivel="h1">
        <p className={estilos.quantidade}>{rotuloQuantidade(resultado.total)}</p>
      </CabecalhoSecao>

      {resultado.obras.length === 0 ? (
        <div className={estilos.vazio}>
          <p>Nenhuma obra com imagem corresponde a essa busca.</p>
          <p>Tente um termo mais curto ou remova o filtro de departamento.</p>
        </div>
      ) : (
        <GradeObras obras={resultado.obras} />
      )}
    </>
  );
}
