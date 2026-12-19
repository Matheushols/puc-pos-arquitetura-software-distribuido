import { GraphQLError } from 'graphql';

type Opcoes = { status?: number; cabecalhos?: Record<string, string> };

/** Errors created by the gateway itself, with the codes of section 19.3. The http part never reaches the body. */
export function erro(codigo: string, mensagem: string, { status, cabecalhos }: Opcoes = {}) {
  const http = status ? { http: { status, ...(cabecalhos ? { headers: cabecalhos } : {}) } } : {};
  return new GraphQLError(mensagem, { extensions: { code: codigo, ...http } });
}

/**
 * A field removed from the operation before it runs. The path goes apart, and not in the error, because the
 * authorization plugin writes the nulls in the wrong place when there are lists or a null parent on the way.
 */
export function recusarCampo(codigo: string, mensagem: string, campo: any, caminho: string[]) {
  return new GraphQLError(mensagem, {
    nodes: [campo], extensions: { code: codigo, caminho: caminho.filter(parte => parte !== '@') },
  });
}

/** Writes null where the refused field would be, in every item of the lists on the way. */
function anular(dado: any, [chave, ...resto]: string[]): any {
  if (dado === null) {
    return null; // the parent does not exist, and neither does the field
  }
  return Array.isArray(dado)
    ? dado.map(item => anular(item, [chave, ...resto]))
    : { ...dado, [chave]: resto.length ? anular(dado?.[chave], resto) : null };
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
  const { code = 'INTERNAL_SERVER_ERROR', http, caminho } = extensoes;
  return new GraphQLError(original.message, {
    path: original.path ?? caminho, nodes: original.nodes, extensions: { code, ...(http ? { http } : {}) },
  });
}

/** 401 only when every field of the operation was refused. A partial answer is 200 with the field null. */
function recusadaPorInteiro({ data, errors }: any) {
  return !!data && Object.values(data).every(valor => valor == null)
    && errors.every((e: any) => e.extensions.code === 'UNAUTHENTICATED' && e.path?.length === 1);
}

/** Without its only field, a refused subscription also fails to start: that second error says nothing. */
function soARecusa(resultado: any) {
  const recusas = resultado?.errors?.filter((e: any) => e.extensions?.caminho) ?? [];
  return recusas.length ? { ...resultado, errors: recusas } : resultado;
}

export function comErrosTraduzidos(resultado: any) {
  if (!resultado?.errors?.length) {
    return resultado;
  }
  const recusados = resultado.errors.map((e: any) => e.extensions?.caminho).filter(Boolean);
  const data = resultado.data === undefined ? undefined : recusados.reduce(anular, resultado.data);
  const traduzido = { ...resultado, ...(data === undefined ? {} : { data }), errors: resultado.errors.map(traduzir) };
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
      onSubscribeResult({ result, setResult }: any) {
        if (!result?.[Symbol.asyncIterator]) {
          return setResult(comErrosTraduzidos(soARecusa(result))); // refused before it started
        }
        return { onNext: (evento: any) => evento.setResult(comErrosTraduzidos(evento.result)) };
      },
    }),
  };
}
