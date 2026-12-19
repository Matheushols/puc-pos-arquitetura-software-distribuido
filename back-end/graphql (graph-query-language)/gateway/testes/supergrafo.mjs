import { readFile } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { buildSchema } from 'graphql';
import { RAIZ } from '../ferramentas/caminhos.mjs';
import { compor } from '../ferramentas/composicao.mjs';

/** Composes from the repository's files into a temporary one, so the tests do not depend on an earlier step. */
export async function textoDoSupergrafo(raiz = RAIZ) {
  const saida = path.join(os.tmpdir(), `garagem-${process.pid}-${Date.now()}.graphql`);
  return readFile(await compor(raiz, saida), 'utf8');
}

export async function supergrafo() {
  return buildSchema(await textoDoSupergrafo(), { assumeValid: true });
}
