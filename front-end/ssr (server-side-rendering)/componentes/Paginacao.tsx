import Link from "next/link";

import IndicadorNavegacao from "@/componentes/IndicadorNavegacao";
import { janelaPaginas, montarUrlListagem, TAMANHO_JANELA_PAGINAS } from "@/lib/paginacao";
import type { FiltrosBusca, ResultadoBusca } from "@/tipos/dominio";

import estilos from "./Paginacao.module.css";

interface PropriedadesPaginacao {
  filtros: FiltrosBusca;
  resultado: ResultadoBusca;
}

export default function Paginacao({ filtros, resultado }: PropriedadesPaginacao) {
  const { pagina, totalPaginas } = resultado;

  if (totalPaginas <= 1) {
    return null;
  }

  return (
    <nav className={estilos.paginacao} aria-label="Paginação">
      {pagina > 1 && (
        <Link className={estilos.passo} href={montarUrlListagem(filtros, pagina - 1)} rel="prev">
          Anterior
          <IndicadorNavegacao />
        </Link>
      )}

      <ol className={estilos.paginas} role="list">
        {janelaPaginas(pagina, totalPaginas, TAMANHO_JANELA_PAGINAS).map((numero) => (
          <li key={numero}>
            {numero === pagina ? (
              <span className={estilos.pagina} aria-current="page">
                {numero}
              </span>
            ) : (
              <Link className={estilos.pagina} href={montarUrlListagem(filtros, numero)} aria-label={`Página ${numero}`}>
                {numero}
                <IndicadorNavegacao />
              </Link>
            )}
          </li>
        ))}
      </ol>

      {pagina < totalPaginas && (
        <Link className={estilos.passo} href={montarUrlListagem(filtros, pagina + 1)} rel="next">
          Próxima
          <IndicadorNavegacao />
        </Link>
      )}
    </nav>
  );
}
