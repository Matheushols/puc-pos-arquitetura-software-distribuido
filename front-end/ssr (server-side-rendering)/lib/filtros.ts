import { ehDepartamento } from "@/lib/departamentos";
import { PAGINA_MAXIMA } from "@/lib/limites";
import type { FiltrosBusca } from "@/tipos/dominio";

export type ParametrosUrl = Record<string, string | string[] | undefined>;

export const COMPRIMENTO_MAXIMO_TERMO = 80;

export const FILTROS_VAZIOS: FiltrosBusca = { termo: "", departamento: null, pagina: 1 };

const PADRAO_INTEIRO = /^\d+$/;

// A repeated key (?q=a&q=b) arrives as an array; only the first value counts.
function primeiroValor(valor: string | string[] | undefined): string {
  if (Array.isArray(valor)) {
    return valor[0] ?? "";
  }

  return valor ?? "";
}

function lerTermo(valor: string): string {
  return valor.trim().slice(0, COMPRIMENTO_MAXIMO_TERMO);
}

// Only a department from the closed list is ever forwarded to the API.
function lerDepartamento(valor: string): string | null {
  return ehDepartamento(valor) ? valor : null;
}

function lerPagina(valor: string): number {
  if (!PADRAO_INTEIRO.test(valor)) {
    return 1;
  }

  const pagina = Number(valor);

  return pagina >= 1 && pagina <= PAGINA_MAXIMA ? pagina : 1;
}

// Query string values are untrusted input, even without authentication.
export function lerFiltros(parametros: ParametrosUrl): FiltrosBusca {
  return {
    termo: lerTermo(primeiroValor(parametros.q)),
    departamento: lerDepartamento(primeiroValor(parametros.departamento)),
    pagina: lerPagina(primeiroValor(parametros.pagina)),
  };
}

export function temFiltroAplicado(filtros: FiltrosBusca): boolean {
  return filtros.termo !== "" || filtros.departamento !== null;
}

export function tituloListagem(filtros: FiltrosBusca): string {
  const base = filtros.termo === "" ? "Obras" : `Busca por “${filtros.termo}”`;
  const comDepartamento = filtros.departamento === null ? base : `${base} em ${filtros.departamento}`;

  return filtros.pagina > 1 ? `${comDepartamento} — página ${filtros.pagina}` : comDepartamento;
}
