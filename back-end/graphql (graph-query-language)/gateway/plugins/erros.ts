import { GraphQLError } from 'graphql';

type Opcoes = { status?: number; cabecalhos?: Record<string, string>; nodes?: any; path?: any };

/** Errors created by the gateway itself, with the codes of section 19.3. The http part never reaches the body. */
export function erro(codigo: string, mensagem: string, { status, cabecalhos, nodes, path }: Opcoes = {}) {
  const http = status ? { http: { status, ...(cabecalhos ? { headers: cabecalhos } : {}) } } : {};
  return new GraphQLError(mensagem, { nodes, path, extensions: { code: codigo, ...http } });
}

const SERVICOS: Record<string, string> = {
  anuncios: 'Serviço de anúncios',
  vendedores: 'Serviço de vendedores',
  precos: 'Serviço de preços',
  interacoes: 'Serviço de interações',
};
const SEM_RESPOSTA = new Set(['DOWNSTREAM_SERVICE_ERROR', 'TIMEOUT_ERROR']);

function subgrafoDe({ serviceName, request }: any): string | undefined {
  return serviceName ?? (request?.url && new URL(request.url).hostname);
}

/**
 * What the client may know about an error. One that arrives with a code was written by the subgraph and is safe to
 * show. When the subgraph did not answer, the client learns which service is out, and never the internal address,
 * the request or the cause that the transport attaches to the error.
 */
export function traduzir(original: any) {
  const extensoes = original.extensions ?? {};
  if (SEM_RESPOSTA.has(extensoes.code) || extensoes.request) {
    const subgrafo = subgrafoDe(extensoes);
    return new GraphQLError(`${SERVICOS[subgrafo ?? ''] ?? 'Serviço'} indisponível`, {
      path: original.path, extensions: { code: 'SUBGRAFO_INDISPONIVEL', subgrafo },
    });
  }
  if (!extensoes.code && extensoes.http?.status === 401) {
    return erro('UNAUTHENTICATED', 'Token inválido ou expirado', { status: 401 });
  }
  const { code = 'INTERNAL_SERVER_ERROR', http } = extensoes;
  return new GraphQLError(original.message, {
    path: original.path, nodes: original.nodes, extensions: { code, ...(http ? { http } : {}) },
  });
}

/** 401 only when there is nothing else in the response. A partial one is 200 with the field null. */
function recusadaPorInteiro({ data, errors }: any) {
  return !!data && Object.values(data).every(valor => valor == null)
    && errors.every((e: any) => e.extensions.code === 'UNAUTHENTICATED');
}

export function comErrosTraduzidos(resultado: any) {
  if (!resultado?.errors?.length) {
    return resultado;
  }
  const traduzido = { ...resultado, errors: resultado.errors.map(traduzir) };
  if (recusadaPorInteiro(traduzido)) {
    traduzido.errors[0].extensions.http = { status: 401 };
  }
  return traduzido;
}

const MARCA_DO_CACHE = '__responseCache';

/** In mutations the response cache plugin leaves behind the fields it added to find the ids. */
export function semMarcasDoCache(valor: any): any {
  if (Array.isArray(valor)) {
    return valor.map(semMarcasDoCache);
  }
  return valor && typeof valor === 'object'
    ? Object.fromEntries(Object.entries(valor).filter(([campo]) => !campo.startsWith(MARCA_DO_CACHE))
      .map(([campo, conteudo]) => [campo, semMarcasDoCache(conteudo)]))
    : valor;
}

export function traduzirErros() {
  return {
    onResultProcess({ result, setResult }: any) {
      if (result?.[Symbol.asyncIterator] || Array.isArray(result)) {
        return; // events of a subscription are translated one by one, below
      }
      const marcado = result?.data && `${MARCA_DO_CACHE}TypeName` in result.data;
      setResult(comErrosTraduzidos(marcado ? { ...result, data: semMarcasDoCache(result.data) } : result));
    },
    onSubscribe: () => ({
      onSubscribeResult: () => ({
        onNext: ({ result, setResult }: any) => setResult(comErrosTraduzidos(result)),
      }),
    }),
  };
}
