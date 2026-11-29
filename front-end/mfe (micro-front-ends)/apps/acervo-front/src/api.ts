export interface Obra {
  id: number;
  titulo: string;
  artista: string | null;
  data: string | null;
  tecnica: string | null;
  origem: string | null;
  imagem: {
    endereco: string;
    largura: number | null;
    altura: number | null;
    descricao: string | null;
    miniatura: string | null;
  };
  endereco: string;
  destaqueDe: string;
}

const tempoLimiteMs = 12_000;

/** The Art Institute refuses browser requests, so this slice only ever talks to its own service. */
export async function buscarObraDoDia(): Promise<Obra> {
  const resposta = await fetch("/api/acervo/destaque", {
    signal: AbortSignal.timeout(tempoLimiteMs),
  });

  if (!resposta.ok) {
    throw new Error(`o servico do acervo respondeu ${resposta.status}`);
  }
  return resposta.json();
}
