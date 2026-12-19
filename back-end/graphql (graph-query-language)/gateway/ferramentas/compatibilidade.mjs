import { CriticalityLevel, diff, DiffRule } from '@graphql-inspector/core';
import { parse, validate } from 'graphql';

/**
 * Section 13. A change is refused when it breaks a registered operation or when it is breaking for any client.
 * Removing a field is accepted only if it was published as @deprecated and no registered operation uses it.
 *
 * @param operacoes list of { nome, texto }
 * @returns {Promise<{ problemas: string[], avisos: string[] }>}
 */
export async function comparar(publicado, novo, operacoes) {
  const mudancas = await diff(publicado, novo, [DiffRule.suppressRemovalOfDeprecatedField]);
  const comNivel = nivel => mudancas.filter(m => m.criticality.level === nivel).map(m => m.message);
  const quebradas = operacoes.flatMap(({ nome, texto }) =>
    validate(novo, parse(texto)).map(e => `a operação registrada ${nome} deixaria de funcionar: ${e.message}`));
  return {
    problemas: [...quebradas, ...comNivel(CriticalityLevel.Breaking)],
    avisos: comNivel(CriticalityLevel.Dangerous),
  };
}
