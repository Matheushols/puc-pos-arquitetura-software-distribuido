// Compares the composed schema with the published one (section 13). Run npm run compor first.
// With --publicar, the new schema becomes the published one, if it is compatible.
import { readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { buildSchema } from 'graphql';
import { GERADO, PUBLICADO } from './caminhos.mjs';
import { comparar } from './compatibilidade.mjs';
import { esquemaPublico, imprimir } from './composicao.mjs';
import { lerOperacoes } from './operacoes.mjs';

const novo = esquemaPublico(await readFile(path.join(GERADO, 'supergraph.graphql'), 'utf8'));
const textoPublicado = await readFile(PUBLICADO, 'utf8').catch(() => imprimir(novo));
const { problemas, avisos } = await comparar(buildSchema(textoPublicado), novo, await lerOperacoes());

avisos.forEach(aviso => console.warn(`cuidado: ${aviso}`));
if (problemas.length) {
  problemas.forEach(problema => console.error(`incompatível: ${problema}`));
  process.exit(1);
}
if (process.argv.includes('--publicar')) {
  await writeFile(PUBLICADO, imprimir(novo));
  console.log('esquema publicado');
} else if (textoPublicado.replaceAll('\r\n', '\n') !== imprimir(novo)) {
  console.error('O esquema mudou sem quebrar ninguém. Rode npm run publicar para registrar a nova versão.');
  process.exit(1);
} else {
  console.log('esquema compatível com o publicado');
}
