import { useId, useState, version } from "react";
import type { Filtro } from "./api";
import { Filtros } from "./componentes/Filtros";
import { ListaSismos } from "./componentes/ListaSismos";
import { MapaSismos } from "./componentes/MapaSismos";
import { formatarTempoDecorrido } from "./formatacao";
import { useAgora } from "./useAgora";
import { useLocalidadeAnunciada } from "./useLocalidadeAnunciada";
import { useSismos } from "./useSismos";

const filtroInicial: Filtro = { magnitude: "2.5", janela: "dia" };
const itensVisiveis = 8;

export function Sismos() {
  const idDoTitulo = useId();
  const [filtro, setFiltro] = useState(filtroInicial);
  const [mostrarTodos, setMostrarTodos] = useState(false);
  const { estado, tentarDeNovo } = useSismos(filtro);
  const agora = useAgora();
  const centro = useLocalidadeAnunciada();

  const sismos = estado.dados?.sismos ?? [];
  const sismosVisiveis = mostrarTodos ? sismos : sismos.slice(0, itensVisiveis);

  return (
    <section
      className="sismos"
      aria-labelledby={idDoTitulo}
      data-modulo="sismos"
      data-framework={`React ${version}`}
      data-versao={__VERSAO__}
    >
      <header className="sismos-cabecalho">
        <h2 id={idDoTitulo}>Atividade sísmica</h2>
        <p className="sismos-resumo" aria-live="polite">
          {estado.dados
            ? `${estado.dados.total} registros · feed gerado ${formatarTempoDecorrido(estado.dados.atualizadoEm, agora)}`
            : "Carregando o feed do USGS…"}
        </p>
      </header>

      <Filtros filtro={filtro} aoMudar={setFiltro} />

      {estado.situacao === "erro" && (
        <div className="sismos-erro" role="alert">
          <p>O serviço de sismos não respondeu{estado.dados ? "; exibindo a última leitura." : "."}</p>
          <button type="button" onClick={tentarDeNovo}>
            Tentar de novo
          </button>
        </div>
      )}

      {estado.dados && (
        <>
          <MapaSismos sismos={sismos} centro={centro} />
          <ListaSismos sismos={sismosVisiveis} centro={centro} agora={agora} />
          {sismos.length > itensVisiveis && (
            <button type="button" className="sismos-mais" onClick={() => setMostrarTodos(!mostrarTodos)}>
              {mostrarTodos ? "Mostrar menos" : `Mostrar todos os ${sismos.length}`}
            </button>
          )}
        </>
      )}
    </section>
  );
}
