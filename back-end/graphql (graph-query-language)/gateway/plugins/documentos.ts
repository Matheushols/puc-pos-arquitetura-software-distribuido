import { createHash } from 'node:crypto';
import { parse, print } from 'graphql';
import { erro } from './erros.ts';

export type Registrados = Record<string, string>;
const CLIENTE_DO_PAINEL = 'garagem-painel';

/** Same text for the same operation, however it was formatted. */
export function normalizar(texto: string) {
  return print(parse(texto, { noLocation: true }));
}

export function identificador(texto: string) {
  return `sha256:${createHash('sha256').update(normalizar(texto)).digest('hex')}`;
}

/**
 * The header says what the client is, and the verified token proves it: otherwise anyone could write
 * "x-cliente: painel-lojista" and send free text in production.
 */
function ePainel(request: Request, jwt: any) {
  return request.headers.get('x-cliente') === 'painel-lojista' && jwt?.payload?.azp === CLIENTE_DO_PAINEL;
}

const naoRegistrado = (mensagem: string) => erro('PERSISTED_DOCUMENT_NOT_FOUND', mensagem, { status: 400 });

/** Section 11.3: registered operations by hash. With textoLivre off, only the dealers' panel may send text. */
export function documentosRegistrados(registrados: Registrados, { textoLivre }: { textoLivre: boolean }) {
  const textos = new Set(Object.values(registrados).map(normalizar));
  return {
    onParams({ params, request, setParams, context }: any) {
      const id = params.documentId ?? new URL(request.url).searchParams.get('documentId');
      if (id) {
        const query = Object.hasOwn(registrados, id) ? registrados[id] : undefined;
        if (!query) {
          throw naoRegistrado('Consulta não registrada');
        }
        const { documentId, ...resto } = params;
        setParams({ ...resto, query });
      } else if (params.query && !textoLivre && !ePainel(request, context.jwt)) {
        throw naoRegistrado('Este cliente só pode enviar consultas registradas');
      }
    },
    /** WebSocket does not go through onParams. There the text is sent, but it has to be a registered one. */
    onParse({ context }: any) {
      return ({ result }: any) => {
        const porWebSocket = context.socket && !(result instanceof Error);
        if (porWebSocket && !textoLivre && !textos.has(print(result))) {
          throw naoRegistrado('Consulta não registrada');
        }
      };
    },
  };
}
