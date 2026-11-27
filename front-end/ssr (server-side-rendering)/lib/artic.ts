/*
 * Data layer for the Art Institute of Chicago API. Imported only by server
 * components, so this code and its requests never reach the browser — which is
 * also why the API is usable at all: it sends no CORS headers.
 */

import "server-only";

import { cacheLife } from "next/cache";
import { cache } from "react";

import { lerIdObra } from "@/lib/identificador";
import { OBRAS_POR_PAGINA, PAGINA_MAXIMA } from "@/lib/limites";
import { extrairParagrafos, normalizarLista, normalizarTexto } from "@/lib/texto";
import type { MiniaturaApi, ObraApi, RespostaBuscaApi, RespostaObraApi } from "@/tipos/api";
import type { FichaObra, FiltrosBusca, Imagem, Obra, ResultadoBusca } from "@/tipos/dominio";

const URL_BASE_API = "https://api.artic.edu/api/v1";

const IDENTIFICACAO_CLIENTE = "Acervo SSR (projeto academico PUC)";

const TEMPO_LIMITE_MS = 8000;

const CAMPOS_LISTA = "id,title,artist_title,date_display,image_id,thumbnail";

const CAMPOS_FICHA = [
  "id",
  "title",
  "artist_title",
  "artist_display",
  "date_display",
  "place_of_origin",
  "medium_display",
  "dimensions",
  "credit_line",
  "department_title",
  "classification_title",
  "style_title",
  "is_public_domain",
  "image_id",
  "thumbnail",
  "term_titles",
  "description",
].join(",");

const FILTRO_COM_IMAGEM = "query[bool][must][0][exists][field]";

const FILTRO_DEPARTAMENTO = "query[bool][must][1][term][department_title.keyword]";

const ORDEM_POR_ID = "sort[id][order]";

const PADRAO_MINIATURA_EMBUTIDA = /^data:image\/(gif|png|jpeg);base64,[A-Za-z0-9+/=]+$/;

type ParametrosApi = Record<string, string | number>;

export class ErroApi extends Error {
  constructor(
    mensagem: string,
    readonly status: number | null,
  ) {
    super(mensagem);
    this.name = "ErroApi";
  }

  get ehNaoEncontrada(): boolean {
    return this.status === 404;
  }
}

/*
 * Only the values are encoded: the brackets in keys like query[bool][must]
 * must reach the API literally, or the filter is silently ignored.
 */
export function montarUrlApi(caminho: string, parametros: ParametrosApi): string {
  const pares = Object.entries(parametros).map(
    ([chave, valor]) => `${chave}=${encodeURIComponent(String(valor))}`,
  );

  return pares.length === 0 ? `${URL_BASE_API}/${caminho}` : `${URL_BASE_API}/${caminho}?${pares.join("&")}`;
}

/*
 * The timeout signal opts fetch out of the framework's automatic memoization,
 * so React's cache() restores it: generateMetadata and the page ask for the
 * same URL within one request and the API is called only once. The URL is the
 * key because it is a primitive; filter objects would never compare equal.
 */
const requisitar = cache(async function requisitar(url: string): Promise<unknown> {
  let resposta: Response;

  try {
    resposta = await fetch(url, {
      headers: { Accept: "application/json", "AIC-User-Agent": IDENTIFICACAO_CLIENTE },
      // Without an explicit timeout a slow API would hold the server render indefinitely.
      signal: AbortSignal.timeout(TEMPO_LIMITE_MS),
    });
  } catch (erro) {
    throw new ErroApi(`API inacessivel em ${url}: ${String(erro)}`, null);
  }

  if (!resposta.ok) {
    throw new ErroApi(`API respondeu ${resposta.status} em ${url}`, resposta.status);
  }

  return resposta.json();
});

function ehObjeto(valor: unknown): valor is Record<string, unknown> {
  return typeof valor === "object" && valor !== null && !Array.isArray(valor);
}

function inteiroPositivo(valor: unknown): number | null {
  return typeof valor === "number" && Number.isInteger(valor) && valor > 0 ? valor : null;
}

// The embedded thumbnail ends up in a CSS url(), so only a base64 image is accepted.
function miniaturaEmbutidaSegura(valor: unknown): string | null {
  return typeof valor === "string" && PADRAO_MINIATURA_EMBUTIDA.test(valor) ? valor : null;
}

function normalizarImagem(idImagem: unknown, miniatura: MiniaturaApi | null | undefined): Imagem | null {
  const id = normalizarTexto(idImagem);

  if (id === null) {
    return null;
  }

  const dadosMiniatura = ehObjeto(miniatura) ? miniatura : {};

  return {
    id,
    largura: inteiroPositivo(dadosMiniatura.width),
    altura: inteiroPositivo(dadosMiniatura.height),
    textoAlternativo: normalizarTexto(dadosMiniatura.alt_text),
    miniaturaEmbutida: miniaturaEmbutidaSegura(dadosMiniatura.lqip),
  };
}

function normalizarObra(dados: ObraApi): Obra | null {
  const id = inteiroPositivo(dados.id);

  if (id === null) {
    return null;
  }

  return {
    id,
    titulo: normalizarTexto(dados.title) ?? "Sem título",
    artista: normalizarTexto(dados.artist_title),
    data: normalizarTexto(dados.date_display),
    imagem: normalizarImagem(dados.image_id, dados.thumbnail),
  };
}

function normalizarFicha(obra: Obra, dados: ObraApi): FichaObra {
  return {
    ...obra,
    artistaCompleto: normalizarTexto(dados.artist_display),
    origem: normalizarTexto(dados.place_of_origin),
    tecnica: normalizarTexto(dados.medium_display),
    dimensoes: normalizarTexto(dados.dimensions),
    credito: normalizarTexto(dados.credit_line),
    departamento: normalizarTexto(dados.department_title),
    classificacao: normalizarTexto(dados.classification_title),
    estilo: normalizarTexto(dados.style_title),
    estaEmDominioPublico: dados.is_public_domain === true,
    termos: normalizarLista(dados.term_titles),
    paragrafosDescricao: extrairParagrafos(dados.description),
  };
}

function normalizarObras(itens: unknown): Obra[] {
  if (!Array.isArray(itens)) {
    return [];
  }

  return itens
    .filter(ehObjeto)
    .map((item) => normalizarObra(item as ObraApi))
    .filter((obra): obra is Obra => obra !== null);
}

function parametrosBusca({ termo, departamento, pagina }: FiltrosBusca): ParametrosApi {
  const parametros: ParametrosApi = {
    page: pagina,
    limit: OBRAS_POR_PAGINA,
    fields: CAMPOS_LISTA,
    [FILTRO_COM_IMAGEM]: "image_id",
  };

  if (termo !== "") {
    parametros.q = termo;
  }

  if (departamento !== null) {
    parametros[FILTRO_DEPARTAMENTO] = departamento;
  }

  return parametros;
}

async function consultarObras(filtros: FiltrosBusca): Promise<ResultadoBusca> {
  const url = montarUrlApi("artworks/search", parametrosBusca(filtros));
  const resposta = await requisitar(url);

  if (!ehObjeto(resposta)) {
    throw new ErroApi(`Resposta invalida em ${url}`, null);
  }

  const { data, pagination } = resposta as RespostaBuscaApi;
  const paginacao = ehObjeto(pagination) ? pagination : {};

  return {
    obras: normalizarObras(data),
    total: inteiroPositivo(paginacao.total) ?? 0,
    pagina: filtros.pagina,
    totalPaginas: Math.min(inteiroPositivo(paginacao.total_pages) ?? 0, PAGINA_MAXIMA),
  };
}

// The unfiltered listing changes little but is not immutable, so it is kept for minutes.
async function consultarObrasSemTermo(departamento: string | null, pagina: number): Promise<ResultadoBusca> {
  "use cache";
  cacheLife("minutes");

  return consultarObras({ termo: "", departamento, pagina });
}

/*
 * A free-text search is never cached: the space of terms is too large for an
 * entry to be reused before it expires. Only the listing without a term is.
 */
export async function buscarObras(filtros: FiltrosBusca): Promise<ResultadoBusca> {
  if (filtros.termo !== "") {
    return consultarObras(filtros);
  }

  return consultarObrasSemTermo(filtros.departamento, filtros.pagina);
}

export async function buscarRecentes(limite: number): Promise<Obra[]> {
  "use cache";
  cacheLife("minutes");

  const url = montarUrlApi("artworks/search", {
    limit: limite,
    fields: CAMPOS_LISTA,
    [FILTRO_COM_IMAGEM]: "image_id",
    [ORDEM_POR_ID]: "desc",
  });
  const resposta = await requisitar(url);

  return ehObjeto(resposta) ? normalizarObras((resposta as RespostaBuscaApi).data) : [];
}

/*
 * Collection metadata rarely changes, so a detail is kept for hours. The null of
 * a missing artwork is cached too; any other failure throws, and a thrown error
 * is never stored, so the next request retries the API.
 */
export async function buscarFicha(id: number): Promise<FichaObra | null> {
  "use cache";
  cacheLife("hours");

  let resposta: unknown;

  try {
    resposta = await requisitar(montarUrlApi(`artworks/${id}`, { fields: CAMPOS_FICHA }));
  } catch (erro) {
    if (erro instanceof ErroApi && erro.ehNaoEncontrada) {
      return null;
    }

    throw erro;
  }

  if (!ehObjeto(resposta)) {
    return null;
  }

  const { data } = resposta as RespostaObraApi;

  if (!ehObjeto(data)) {
    return null;
  }

  const obra = normalizarObra(data);

  return obra === null ? null : normalizarFicha(obra, data);
}

export async function buscarFichaPorSegmento(segmento: string): Promise<FichaObra | null> {
  const id = lerIdObra(segmento);

  return id === null ? null : buscarFicha(id);
}
