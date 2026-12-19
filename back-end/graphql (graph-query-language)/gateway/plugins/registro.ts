import { nomeDaOperacao, pedidoDe } from './pedido.ts';

type Escrever = (linha: string) => void;

/**
 * One line per operation, refused ones included, with the error codes: a 200 may carry errors, so the HTTP status
 * alone says little (section 19.3). Variables are left out because they may have personal data.
 */
export function registrarOperacoes(escrever: Escrever = console.log) {
  const anotar = (linha: object) => escrever(JSON.stringify(linha));
  return {
    onResultProcess({ request, result, serverContext }: any) {
      const { inicio, documento, custo } = pedidoDe(request);
      anotar({
        operacao: nomeDaOperacao(documento, serverContext.params?.operationName),
        ms: Math.round(performance.now() - inicio),
        custo,
        logado: !!serverContext.jwt,
        erros: codigos(result?.errors),
        rastro: serverContext.rastro?.split('-')[1],
      });
    },
    onSubscribe({ args }: any) {
      const contexto = args.contextValue;
      if (contexto.socket) {
        anotar({ operacao: nomeDaOperacao(args.document, args.operationName), transporte: 'websocket', logado: !!contexto.jwt });
      }
    },
  };
}

function codigos(erros: any[] | undefined) {
  const contagem: Record<string, number> = {};
  for (const e of erros ?? []) {
    const codigo = e.extensions?.code ?? 'INTERNAL_SERVER_ERROR';
    contagem[codigo] = (contagem[codigo] ?? 0) + 1;
  }
  return contagem;
}
