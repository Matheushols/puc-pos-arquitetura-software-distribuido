import Link from "next/link";
import { connection } from "next/server";

import CabecalhoSecao from "@/componentes/CabecalhoSecao";
import DestaqueObra from "@/componentes/DestaqueObra";
import FormularioBusca from "@/componentes/FormularioBusca";
import GradeObras from "@/componentes/GradeObras";
import { buscarFicha, buscarRecentes } from "@/lib/artic";
import { idObraDoDia, QUANTIDADE_RECENTES } from "@/lib/destaque";
import { FILTROS_VAZIOS } from "@/lib/filtros";

import estilos from "./ConteudoInicio.module.css";

export default async function ConteudoInicio() {
  // The artwork of the day depends on the current date, so it is decided per request.
  await connection();

  const [destaque, recentes] = await Promise.all([
    buscarFicha(idObraDoDia(new Date())),
    buscarRecentes(QUANTIDADE_RECENTES),
  ]);

  return (
    <>
      {destaque !== null && destaque.imagem !== null && <DestaqueObra obra={destaque} imagem={destaque.imagem} />}

      <FormularioBusca filtros={FILTROS_VAZIOS} />

      <section className={`container ${estilos.secao}`} aria-labelledby="recentes-titulo">
        <CabecalhoSecao titulo="Entradas recentes" idTitulo="recentes-titulo">
          <Link href="/obras">Ver todo o acervo</Link>
        </CabecalhoSecao>
        <GradeObras obras={recentes} />
      </section>
    </>
  );
}
