import type { Imagem } from "@/tipos/dominio";

const URL_BASE_IIIF = "https://www.artic.edu/iiif/2";

const PROPORCAO_PADRAO = "4 / 5";

export const LARGURA_GRADE = 400;

export const LARGURA_FICHA = 1200;

export const LARGURA_AMPLIADA = 2400;

// Asks the IIIF server for the exact width instead of resizing a larger file in CSS.
export function montarUrlImagem(imagem: Imagem, largura: number): string {
  return `${URL_BASE_IIIF}/${encodeURIComponent(imagem.id)}/full/${largura},/0/default.jpg`;
}

export function proporcaoDe(imagem: Imagem): string {
  if (imagem.largura === null || imagem.altura === null) {
    return PROPORCAO_PADRAO;
  }

  return `${imagem.largura} / ${imagem.altura}`;
}

export function alturaPara(imagem: Imagem, largura: number): number | undefined {
  if (imagem.largura === null || imagem.altura === null) {
    return undefined;
  }

  return Math.round((largura * imagem.altura) / imagem.largura);
}
