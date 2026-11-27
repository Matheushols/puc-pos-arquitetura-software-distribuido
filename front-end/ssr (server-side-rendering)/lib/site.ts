export const NOME_APLICACAO = "Acervo";

export const DESCRICAO_APLICACAO =
  "O acervo do Art Institute of Chicago, renderizado no servidor e navegado no cliente.";

// segmento is the top-level route segment; the home page has none.
export const ITENS_MENU = [
  { caminho: "/", rotulo: "Início", segmento: null },
  { caminho: "/obras", rotulo: "Obras", segmento: "obras" },
  { caminho: "/sobre", rotulo: "Sobre", segmento: "sobre" },
] as const;
