const ENTIDADES_NOMEADAS: Record<string, string> = {
  amp: "&",
  lt: "<",
  gt: ">",
  quot: '"',
  apos: "'",
  nbsp: " ",
};

export function normalizarTexto(valor: unknown): string | null {
  if (typeof valor !== "string") {
    return null;
  }

  const texto = valor.replace(/\s+/g, " ").trim();

  return texto === "" ? null : texto;
}

export function normalizarLista(valores: unknown): string[] {
  if (!Array.isArray(valores)) {
    return [];
  }

  return valores.map(normalizarTexto).filter((texto): texto is string => texto !== null);
}

function decodificarEntidades(texto: string): string {
  return texto.replace(/&(#x[0-9a-f]+|#\d+|[a-z]+);/gi, (entidade, codigo: string) => {
    if (codigo.startsWith("#x") || codigo.startsWith("#X")) {
      return String.fromCodePoint(parseInt(codigo.slice(2), 16));
    }

    if (codigo.startsWith("#")) {
      return String.fromCodePoint(parseInt(codigo.slice(1), 10));
    }

    return ENTIDADES_NOMEADAS[codigo.toLowerCase()] ?? entidade;
  });
}

/*
 * The description field arrives as HTML. It is reduced to plain paragraphs so
 * that nothing from the API is ever injected as markup.
 */
export function extrairParagrafos(html: unknown): string[] {
  if (typeof html !== "string") {
    return [];
  }

  const comQuebras = html.replace(/<\/p>|<br\s*\/?>/gi, "\n");
  const semMarcacao = comQuebras.replace(/<[^>]*>/g, "");

  return normalizarLista(decodificarEntidades(semMarcacao).split("\n"));
}

export function resumir(texto: string, limite: number): string {
  if (texto.length <= limite) {
    return texto;
  }

  return `${texto.slice(0, limite - 1).trimEnd()}…`;
}

export function legendaDe(obra: { artista: string | null; data: string | null }): string {
  return [obra.artista, obra.data].filter((parte) => parte !== null).join(", ");
}

export function formatarNumero(valor: number): string {
  return new Intl.NumberFormat("pt-BR").format(valor);
}
