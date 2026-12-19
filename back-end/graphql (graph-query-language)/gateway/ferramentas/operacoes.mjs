import { readdir, readFile } from 'node:fs/promises';
import path from 'node:path';
import { OPERACOES } from './caminhos.mjs';

/** The operations the clients really use, one per file. */
export async function lerOperacoes() {
  const arquivos = (await readdir(OPERACOES)).filter(nome => nome.endsWith('.graphql')).sort();
  return Promise.all(arquivos.map(async nome => ({
    nome: path.basename(nome, '.graphql'),
    texto: await readFile(path.join(OPERACOES, nome), 'utf8'),
  })));
}
