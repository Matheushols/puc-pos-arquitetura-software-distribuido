import type { Metadata } from "next";

import { LARGURA_FICHA, montarUrlImagem } from "@/lib/imagem";
import { DESCRICAO_APLICACAO, NOME_APLICACAO } from "@/lib/site";
import { formatarNumero, legendaDe, resumir } from "@/lib/texto";
import type { FichaObra, Obra, ResultadoBusca } from "@/tipos/dominio";

const LIMITE_DESCRICAO = 160;

interface DadosMetadados {
  titulo: string;
  descricao: string;
  imagem?: string;
}

/*
 * A page-level openGraph object replaces the layout's instead of merging with
 * it, so every route rebuilds the whole block from one place.
 */
function montarMetadados({ titulo, descricao, imagem }: DadosMetadados): Metadata {
  return {
    title: titulo,
    description: descricao,
    openGraph: {
      type: "website",
      siteName: NOME_APLICACAO,
      title: titulo,
      description: descricao,
      images: imagem === undefined ? undefined : [imagem],
    },
  };
}

function urlImagemCompartilhada(obra: Obra): string | undefined {
  return obra.imagem === null ? undefined : montarUrlImagem(obra.imagem, LARGURA_FICHA);
}

export function metadadosInicio(destaque: FichaObra | null): Metadata {
  const metadados = montarMetadados({
    titulo: `${NOME_APLICACAO} — Art Institute of Chicago`,
    descricao: DESCRICAO_APLICACAO,
    imagem: destaque === null ? undefined : urlImagemCompartilhada(destaque),
  });

  // The root title is absolute: the "%s · Acervo" template would repeat the name.
  return { ...metadados, title: { absolute: `${NOME_APLICACAO} — Art Institute of Chicago` } };
}

export function metadadosListagem(titulo: string, resultado: ResultadoBusca): Metadata {
  return montarMetadados({
    titulo,
    descricao: `${formatarNumero(resultado.total)} obras do Art Institute of Chicago.`,
    imagem: resultado.obras[0] === undefined ? undefined : urlImagemCompartilhada(resultado.obras[0]),
  });
}

export function metadadosFicha(ficha: FichaObra): Metadata {
  const titulo = ficha.artista === null ? ficha.titulo : `${ficha.titulo} — ${ficha.artista}`;
  const descricao = ficha.paragrafosDescricao[0] ?? legendaDe(ficha);

  return montarMetadados({
    titulo,
    descricao: resumir(descricao === "" ? DESCRICAO_APLICACAO : descricao, LIMITE_DESCRICAO),
    imagem: urlImagemCompartilhada(ficha),
  });
}

export function metadadosPagina(titulo: string, descricao: string): Metadata {
  return montarMetadados({ titulo, descricao });
}
