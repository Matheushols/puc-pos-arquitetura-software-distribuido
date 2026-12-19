import { erro } from './erros.ts';

/** Section 11.4: open subscriptions per WebSocket connection. */
export function limitarAssinaturas(maximo: number) {
  const abertas = new WeakMap<object, number>();
  const somar = (conexao: object, quanto: number) => abertas.set(conexao, (abertas.get(conexao) ?? 0) + quanto);
  return {
    /** Queries and mutations go over HTTP, where the cache, the limits and the registered documents are. */
    onExecute({ args, setResultAndStopExecution }: any) {
      if (args.contextValue.socket) {
        setResultAndStopExecution({ errors: [erro('BAD_REQUEST', 'Por WebSocket, só assinaturas')] });
      }
    },
    onSubscribe({ args, setResultAndStopExecution }: any) {
      const conexao = args.contextValue.socket;
      if (!conexao) {
        return; // SSE: each subscription is its own HTTP request
      }
      if ((abertas.get(conexao) ?? 0) >= maximo) {
        setResultAndStopExecution({ errors: [erro('SUBSCRIPTION_LIMIT_EXCEEDED',
          `Máximo de ${maximo} assinaturas por conexão`)] });
        return;
      }
      somar(conexao, 1);
      let encerrada = false;
      const encerrar = () => {
        if (!encerrada) {
          encerrada = true;
          somar(conexao, -1);
        }
      };
      return {
        onSubscribeResult: ({ result }: any) =>
          result?.[Symbol.asyncIterator] ? { onEnd: encerrar } : void encerrar(),
        onSubscribeError: encerrar,
      };
    },
  };
}
