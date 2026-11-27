import Link from "next/link";

import CabecalhoSecao from "@/componentes/CabecalhoSecao";
import DestaqueObra from "@/componentes/DestaqueObra";
import FormularioBusca from "@/componentes/FormularioBusca";
import GradeObras from "@/componentes/GradeObras";
import TrechoTransmitido from "@/componentes/TrechoTransmitido";
import { buscarRecentes } from "@/lib/artic";
import { buscarDestaqueDoDia, QUANTIDADE_RECENTES } from "@/lib/destaque";
import { FILTROS_VAZIOS } from "@/lib/filtros";

import estilos from "./ConteudoInicio.module.css";

export default async function ConteudoInicio() {
  const [destaque, recentes] = await Promise.all([buscarDestaqueDoDia(), buscarRecentes(QUANTIDADE_RECENTES)]);

  return (
    <TrechoTransmitido>
      {destaque !== null && destaque.imagem !== null && <DestaqueObra obra={destaque} imagem={destaque.imagem} />}

      <FormularioBusca filtros={FILTROS_VAZIOS} />

      <section className={`container ${estilos.secao}`} aria-labelledby="recentes-titulo">
        <CabecalhoSecao titulo="Entradas recentes" idTitulo="recentes-titulo">
          <Link href="/obras">Ver todo o acervo</Link>
        </CabecalhoSecao>
        <GradeObras obras={recentes} />
      </section>
    </TrechoTransmitido>
  );
}
