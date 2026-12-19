import { getOperationAST, parse } from 'graphql';

const VALIDADE_MS = 60_000;

function eMutation(contexto: any) {
  const { query, operationName } = contexto.params ?? {};
  return !!query && getOperationAST(parse(query), operationName)?.operation === 'mutation';
}

/**
 * Section 12: only visitors read from and write to the shared cache. Mutations go through it for another reason:
 * the ids in their results are what removes the old answers.
 */
export const cacheDeRespostas = {
  session: () => null,
  ttl: VALIDADE_MS,
  // without params it is a WebSocket operation, which has no HTTP request to make a key of
  enabled: (_request: Request, contexto: any) => !!contexto?.params && (!contexto.jwt || eMutation(contexto)),
};

/** A registered public query by GET may also be kept by a CDN. Anything else may not be stored by anyone. */
export function cacheHttp() {
  const publicas = new WeakSet<Request>();
  return {
    onResultProcess({ request, result, serverContext }: any) {
      const registrada = request.method === 'GET' && new URL(request.url).searchParams.has('documentId');
      if (registrada && !serverContext.jwt && result?.data && !result.errors?.length) {
        publicas.add(request);
      }
    },
    onResponse({ request, response, serverContext }: any) {
      if (serverContext?.params || publicas.has(request)) {
        response.headers.set('cache-control',
          publicas.has(request) ? `public, max-age=${VALIDADE_MS / 1000}` : 'no-store');
      }
    },
  };
}
