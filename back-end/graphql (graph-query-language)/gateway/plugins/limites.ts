import { getOperationAST, getVariableValues, Kind, visit, type DocumentNode, type FragmentDefinitionNode } from 'graphql';
import { medir } from './custo.ts';
import { erro } from './erros.ts';
import { pedidoDe } from './pedido.ts';

export type Limites = { custo: number; profundidade: number; apelidos: number };
const RECUSADA = { status: 400 };

function contarApelidos(documento: DocumentNode) {
  let total = 0;
  visit(documento, { Field: no => void (total += no.alias ? 1 : 0) });
  return total;
}

function fragmentosDe(documento: DocumentNode) {
  return Object.fromEntries(documento.definitions
    .filter((d): d is FragmentDefinitionNode => d.kind === Kind.FRAGMENT_DEFINITION)
    .map(fragmento => [fragmento.name.value, fragmento]));
}

/** @returns the estimated cost, or the error that refuses the operation */
export function avaliar(args: any, limites: Limites): { custo: number; recusa?: ReturnType<typeof erro> } {
  const operacao = getOperationAST(args.document, args.operationName);
  if (!operacao) {
    return { custo: 0 }; // the executor explains what is wrong with the operation name
  }
  const apelidos = contarApelidos(args.document);
  if (apelidos > limites.apelidos) {
    return { custo: 0, recusa: erro('MAX_ALIASES_EXCEEDED',
      `A consulta tem ${apelidos} apelidos. O máximo é ${limites.apelidos}`, RECUSADA) };
  }
  const { coerced, errors } = getVariableValues(args.schema, operacao.variableDefinitions ?? [], args.variableValues ?? {});
  if (errors) {
    return { custo: 0 }; // same: the executor reports the invalid variables before running anything
  }
  const { custo, profundidade } = medir(args.schema, operacao, fragmentosDe(args.document), coerced);
  if (profundidade > limites.profundidade) {
    return { custo, recusa: erro('MAX_DEPTH_EXCEEDED',
      `A consulta tem profundidade ${profundidade}. O máximo é ${limites.profundidade}`, RECUSADA) };
  }
  if (custo > limites.custo) {
    return { custo, recusa: erro('COST_ESTIMATED_TOO_EXPENSIVE',
      `O custo estimado é ${custo}. O máximo é ${limites.custo}`, RECUSADA) };
  }
  return { custo };
}

/**
 * Refuses expensive operations before any subgraph is called. Over HTTP this happens when the context is built,
 * right after the validation. Over WebSocket the variables only arrive with the subscription.
 */
export function limitar(limites: Limites, { mostrarCusto }: { mostrarCusto: boolean }) {
  return {
    onContextBuilding({ context }: any) {
      const pedido = context.request && pedidoDe(context.request);
      if (!pedido?.documento) {
        return;
      }
      const { custo, recusa } = avaliar({
        schema: pedido.schema, document: pedido.documento,
        operationName: context.params.operationName, variableValues: context.params.variables,
      }, limites);
      pedido.custo = custo;
      if (recusa) {
        throw recusa;
      }
    },
    onExecute({ args }: any) {
      const pedido = args.contextValue.request && pedidoDe(args.contextValue.request);
      return mostrarCusto && pedido ? {
        onExecuteDone({ result, setResult }: any) {
          const custo = { estimado: pedido.custo, maximo: limites.custo };
          setResult({ ...result, extensions: { ...result.extensions, custo } });
        },
      } : undefined;
    },
    onSubscribe({ args, setResultAndStopExecution }: any) {
      const recusa = args.contextValue.socket && avaliar(args, limites).recusa;
      if (recusa) {
        setResultAndStopExecution({ errors: [recusa] });
      }
    },
  };
}
