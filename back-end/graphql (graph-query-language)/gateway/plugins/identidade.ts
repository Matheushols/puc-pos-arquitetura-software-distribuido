import { randomBytes } from 'node:crypto';
import { erro } from './erros.ts';

type Identidade = { id: string; papeis: string; vendedor: string };
const VISITANTE: Identidade = { id: '', papeis: '', vendedor: '' };
const TRACEPARENT = /^00-[0-9a-f]{32}-[0-9a-f]{16}-[0-9a-f]{2}$/;

/** Only what the subgraphs need from the verified token. */
export function identidadeDe(payload: any): Identidade {
  return payload?.sub
    ? { id: payload.sub, papeis: papeisDe(payload).join(','), vendedor: payload.vendedor_id ?? '' }
    : VISITANTE;
}

export function papeisDe(payload: any): string[] {
  return payload?.realm_access?.roles ?? [];
}

/** The same trace from the gateway to every subgraph: continues the client's or starts a new one. */
function rastro(recebido: string | undefined) {
  return recebido && TRACEPARENT.test(recebido)
    ? recebido
    : `00-${randomBytes(16).toString('hex')}-${randomBytes(8).toString('hex')}-01`;
}

/** Runs after the JWT plugin. Fills what CABECALHOS_INTERNOS interpolates. */
export function identificar() {
  return {
    onContextBuilding({ context, extendContext }: any) {
      extendContext({
        identidade: identidadeDe(context.jwt?.payload),
        rastro: rastro(context.headers?.traceparent),
      });
    },
  };
}

const IDENTIDADE = {
  'x-garagem-usuario': '{context.identidade.id}',
  'x-garagem-papeis': '{context.identidade.papeis}',
  'x-garagem-vendedor': '{context.identidade.vendedor}',
};

/** The client's own headers are never forwarded, so nobody can send these from outside (section 20, API2). */
export const CABECALHOS_INTERNOS = Object.entries({ ...IDENTIDADE, traceparent: '{context.rastro}' });
/** Over WebSocket they go in connection_init: one connection per user, and never a shared one. */
export const IDENTIDADE_NA_CONEXAO = IDENTIDADE;

/** @authenticated and @requiresScopes, field by field: the refused field is null and the rest is answered. */
export const autorizacaoPorCampo = {
  mode: 'protect-granular' as const,
  rejectUnauthenticated: false,
  resolveUserFn: (context: any) => context.jwt?.payload,
  extractScopes: papeisDe,
  validateUser({ user, fieldNode, path, fieldAuthArgs, typeAuthArgs, fieldScopes, typeScopes, userScopes }: any) {
    const exigidos = fieldScopes ?? typeScopes;
    if (!user && (fieldAuthArgs || typeAuthArgs || exigidos)) {
      return erro('UNAUTHENTICATED', 'Faça login para ver este campo', { nodes: [fieldNode], path });
    }
    if (exigidos && !exigidos.some((grupo: string[]) => grupo.every(papel => userScopes.includes(papel)))) {
      return erro('FORBIDDEN', 'Sem permissão para esta operação', { nodes: [fieldNode], path });
    }
  },
};
