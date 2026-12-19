import { getOperationAST, type DocumentNode, type GraphQLSchema } from 'graphql';

export type Pedido = { inicio: number; schema?: GraphQLSchema; documento?: DocumentNode; custo?: number };

/** What the plugins learn about one HTTP request along the way. It disappears together with the request. */
const pedidos = new WeakMap<Request, Pedido>();

export function pedidoDe(request: Request): Pedido {
  let pedido = pedidos.get(request);
  if (!pedido) {
    pedido = { inicio: performance.now() };
    pedidos.set(request, pedido);
  }
  return pedido;
}

export function nomeDaOperacao(documento?: DocumentNode, operationName?: string | null) {
  return operationName ?? (documento && getOperationAST(documento)?.name?.value) ?? 'anonima';
}

/** Runs before the others: opens the record of the request and keeps the document that passed the validation. */
export function acompanharPedido() {
  return {
    onRequestParse: ({ request }: any) => void pedidoDe(request),
    onValidate({ params, context }: any) {
      if (context.request) {
        Object.assign(pedidoDe(context.request), { schema: params.schema, documento: params.documentAST });
      }
    },
  };
}
