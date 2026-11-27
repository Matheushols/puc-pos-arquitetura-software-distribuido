import AlternadorDensidade from "@/componentes/AlternadorDensidade";
import CabecalhoSecao from "@/componentes/CabecalhoSecao";
import FiltrosAplicados from "@/componentes/FiltrosAplicados";
import FormularioBusca from "@/componentes/FormularioBusca";
import GradeObras from "@/componentes/GradeObras";
import Paginacao from "@/componentes/Paginacao";
import TrechoTransmitido from "@/componentes/TrechoTransmitido";
import { buscarObras } from "@/lib/artic";
import { lerFiltros, temFiltroAplicado, tituloListagem, type ParametrosUrl } from "@/lib/filtros";
import { formatarNumero } from "@/lib/texto";

import estilos from "./ListagemObras.module.css";

function rotuloQuantidade(total: number): string {
  return `${formatarNumero(total)} ${total === 1 ? "obra" : "obras"}`;
}

/*
 * Reads the query string and fetches inside the same Suspense boundary, since
 * the form needs the current values to render.
 */
export default async function ListagemObras({ parametros }: { parametros: Promise<ParametrosUrl> }) {
  const filtros = lerFiltros(await parametros);
  const resultado = await buscarObras(filtros);

  return (
    <TrechoTransmitido>
      {/* The key remounts the uncontrolled fields when the URL changes on a client navigation. */}
      <FormularioBusca key={`${filtros.termo}|${filtros.departamento}`} filtros={filtros} />

      <section className={`container ${estilos.secao}`}>
        <CabecalhoSecao titulo={tituloListagem(filtros)} nivel="h1">
          <p className={estilos.quantidade}>{rotuloQuantidade(resultado.total)}</p>
        </CabecalhoSecao>

        {temFiltroAplicado(filtros) && <FiltrosAplicados filtros={filtros} />}

        {resultado.obras.length === 0 ? (
          <div className={estilos.vazio}>
            <p>Nenhuma obra com imagem corresponde a essa busca.</p>
            <p>Tente um termo mais curto ou remova o filtro de departamento.</p>
          </div>
        ) : (
          <>
            <AlternadorDensidade>
              <GradeObras obras={resultado.obras} />
            </AlternadorDensidade>
            <Paginacao filtros={filtros} resultado={resultado} />
          </>
        )}
      </section>
    </TrechoTransmitido>
  );
}
