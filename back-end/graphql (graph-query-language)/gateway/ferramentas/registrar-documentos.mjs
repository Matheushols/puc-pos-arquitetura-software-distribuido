// Build step of the clients: every .graphql file in operacoes/ becomes an allowed document.
// With --conferir (CI), only checks that the registered file is up to date.
import { readFile, writeFile } from 'node:fs/promises';
import { identificador, normalizar } from '../plugins/documentos.ts';
import { DOCUMENTOS } from './caminhos.mjs';
import { lerOperacoes } from './operacoes.mjs';

const registrados = Object.fromEntries((await lerOperacoes())
  .map(({ texto }) => [identificador(texto), normalizar(texto)]));
const conteudo = JSON.stringify(registrados, null, 2) + '\n';

if (process.argv.includes('--conferir')) {
  const atual = (await readFile(DOCUMENTOS, 'utf8')).replaceAll('\r\n', '\n');
  if (atual !== conteudo) {
    console.error('documentos-permitidos.json está desatualizado: rode npm run registrar');
    process.exit(1);
  }
  console.log(`${Object.keys(registrados).length} documentos registrados, todos em dia`);
} else {
  await writeFile(DOCUMENTOS, conteudo);
  console.log(`${Object.keys(registrados).length} documentos registrados`);
}
