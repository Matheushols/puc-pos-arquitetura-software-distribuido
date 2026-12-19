import { execFile } from 'node:child_process';
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import { promisify } from 'node:util';
import { buildASTSchema, Kind, lexicographicSortSchema, parse, printSchema, visit } from 'graphql';
import { GATEWAY, GERADO } from './caminhos.mjs';

const executar = promisify(execFile);
const MESH_COMPOSE = path.join(GATEWAY, 'node_modules/@graphql-mesh/compose-cli/esm/bin.js');
const DA_FEDERACAO = /^(join|link)__|^TransportEntry$|^_/;
const PARA_O_CLIENTE = new Set(['deprecated', 'specifiedBy', 'oneOf']);

/**
 * Runs the same composer as the Docker Compose, reading the subgraphs from `raiz`.
 * @returns {Promise<string>} path of the supergraph
 */
export async function compor(raiz, saida = path.join(GERADO, 'supergraph.graphql')) {
  await mkdir(path.dirname(saida), { recursive: true });
  try {
    await executar(process.execPath, [MESH_COMPOSE, '-o', saida], {
      cwd: GATEWAY,
      env: { ...process.env, ESQUEMAS: raiz.replaceAll('\\', '/').replace(/\/$/, ''), DEBUG: '' },
    });
  } catch (e) {
    throw new Error(`a composição falhou:\n${e.stderr || e.stdout || e.message}`);
  }
  return saida;
}

/** The supergraph as the clients see it: without the federation machinery and without @inaccessible fields. */
export function esquemaPublico(supergrafo) {
  const semFederacao = visit(parse(supergrafo), {
    enter(no) {
      const interno = no.name && DA_FEDERACAO.test(no.name.value) && no.kind.endsWith('Definition');
      const inacessivel = no.directives?.some(d => d.name.value === 'inaccessible');
      if (interno || inacessivel || no.kind === Kind.DIRECTIVE_DEFINITION) {
        return null;
      }
      return no.kind === Kind.DIRECTIVE && !PARA_O_CLIENTE.has(no.name.value) ? null : undefined;
    },
  });
  return lexicographicSortSchema(buildASTSchema(semFederacao));
}

export function imprimir(esquema) {
  return printSchema(esquema) + '\n';
}
