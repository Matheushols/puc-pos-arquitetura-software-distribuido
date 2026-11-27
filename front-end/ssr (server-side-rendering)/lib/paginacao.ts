import type { FiltrosBusca } from "@/tipos/dominio";

export const TAMANHO_JANELA_PAGINAS = 5;

// Window of page numbers centered on the current one, without exceeding the bounds.
export function janelaPaginas(paginaAtual: number, totalPaginas: number, tamanho: number): number[] {
  if (totalPaginas < 1) {
    return [];
  }

  const tamanhoReal = Math.min(tamanho, totalPaginas);
  const primeira = Math.max(1, Math.min(paginaAtual - Math.floor(tamanhoReal / 2), totalPaginas - tamanhoReal + 1));

  return Array.from({ length: tamanhoReal }, (_, indice) => primeira + indice);
}

// Every link carries the active filters, so the whole listing state lives in the URL.
export function montarUrlListagem(filtros: FiltrosBusca, pagina: number): string {
  const parametros = new URLSearchParams();

  if (filtros.termo !== "") {
    parametros.set("q", filtros.termo);
  }

  if (filtros.departamento !== null) {
    parametros.set("departamento", filtros.departamento);
  }

  if (pagina > 1) {
    parametros.set("pagina", String(pagina));
  }

  const consulta = parametros.toString();

  return consulta === "" ? "/obras" : `/obras?${consulta}`;
}
