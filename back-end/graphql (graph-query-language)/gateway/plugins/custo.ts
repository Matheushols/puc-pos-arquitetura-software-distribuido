import {
  getArgumentValues, getNamedType, isCompositeType, isListType, isObjectType, getNullableType, Kind,
  type FragmentDefinitionNode, type GraphQLField, type GraphQLSchema, type OperationDefinitionNode,
  type SelectionSetNode,
} from 'graphql';

/** Relay wrappers are only structure: they cost nothing, and what they carry is counted. */
const ESTRUTURA = /(Connection|Edge)$|^PageInfo$/;
const TAMANHO_SEM_ARGUMENTO = 100;

type Medida = { custo: number; profundidade: number };
type Tamanhos = Record<string, number>;

/** A directive of the supergraph, wherever the schema was built from. */
function diretiva(alvo: any, nome: string): any {
  const daExtensao = alvo.extensions?.directives?.[nome];
  if (daExtensao) {
    return Array.isArray(daExtensao) ? daExtensao[0] : daExtensao;
  }
  const no = alvo.astNode?.directives?.find((d: any) => d.name.value === nome);
  return no && Object.fromEntries(no.arguments.map((a: any) => [a.name.value, valorLiteral(a.value)]));
}

function valorLiteral(no: any): any {
  return no.kind === Kind.LIST ? no.values.map(valorLiteral) : no.kind === Kind.INT ? Number(no.value) : no.value;
}

/**
 * Measures an operation before running it (section 11): each object costs 1, or the weight in @cost, and a list
 * with @listSize multiplies what is inside it by the size asked.
 *
 * Each fragment is measured once, so a small document that nests fragments cannot make this function expensive.
 */
export function medir(schema: GraphQLSchema, operacao: OperationDefinitionNode,
    fragmentos: Record<string, FragmentDefinitionNode>, variaveis: Record<string, unknown>): Medida {
  const medidos = new Map<string, Medida>();

  function medirSelecao(selecao: SelectionSetNode, tipo: any, tamanhos: Tamanhos): Medida {
    const total = { custo: 0, profundidade: 0 };
    for (const no of selecao.selections) {
      const parte = no.kind === Kind.FIELD ? medirCampo(no, tipo, tamanhos)
        : no.kind === Kind.INLINE_FRAGMENT
          ? medirSelecao(no.selectionSet, no.typeCondition ? schema.getType(no.typeCondition.name.value) : tipo, tamanhos)
          : medirFragmento(no.name.value, tamanhos);
      total.custo += parte.custo;
      total.profundidade = Math.max(total.profundidade, parte.profundidade);
    }
    return total;
  }

  function medirFragmento(nome: string, tamanhos: Tamanhos): Medida {
    const chave = `${nome}:${JSON.stringify(tamanhos)}`;
    let medida = medidos.get(chave);
    if (!medida) {
      const fragmento = fragmentos[nome];
      medida = medirSelecao(fragmento.selectionSet, schema.getType(fragmento.typeCondition.name.value), tamanhos);
      medidos.set(chave, medida);
    }
    return medida;
  }

  function medirCampo(no: any, tipo: any, tamanhosDoPai: Tamanhos): Medida {
    const campo = 'getFields' in tipo ? tipo.getFields()[no.name.value] : undefined;
    if (!campo) {
      return { custo: 0, profundidade: 0 }; // introspection
    }
    const tipoDoCampo = getNamedType(campo.type);
    if (!isCompositeType(tipoDoCampo)) {
      return { custo: diretiva(campo, 'cost')?.weight ?? 0, profundidade: 1 };
    }
    const { vezes, tamanhos } = tamanhoDaLista(campo, no, tamanhosDoPai);
    const dentro = medirSelecao(no.selectionSet, tipoDoCampo, tamanhos);
    const peso = diretiva(campo, 'cost')?.weight ?? pesoDoTipo(tipoDoCampo);
    return { custo: vezes * (peso + dentro.custo), profundidade: 1 + dentro.profundidade };
  }

  /** In a connection the size asked belongs to its edges, and not to the connection itself. */
  function tamanhoDaLista(campo: GraphQLField<any, any>, no: any, tamanhosDoPai: Tamanhos) {
    const regra = diretiva(campo, 'listSize');
    if (!regra) {
      return { vezes: isListType(getNullableType(campo.type)) ? tamanhosDoPai[campo.name] ?? 1 : 1, tamanhos: {} };
    }
    const argumentos = getArgumentValues(campo, no, variaveis);
    const pedido = Math.max(0, ...regra.slicingArguments.map((nome: string) =>
      (argumentos[nome] as number | undefined) ?? TAMANHO_SEM_ARGUMENTO));
    return regra.sizedFields?.length
      ? { vezes: 1, tamanhos: Object.fromEntries(regra.sizedFields.map((nome: string) => [nome, pedido])) }
      : { vezes: pedido, tamanhos: {} };
  }

  const raiz = schema.getRootType(operacao.operation);
  return medirSelecao(operacao.selectionSet, raiz, {});
}

function pesoDoTipo(tipo: any) {
  return isObjectType(tipo) && ESTRUTURA.test(tipo.name) ? 0 : 1;
}
