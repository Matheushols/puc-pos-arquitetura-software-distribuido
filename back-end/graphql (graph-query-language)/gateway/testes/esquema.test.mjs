import assert from 'node:assert/strict';
import { cp, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { after, before, test } from 'node:test';
import { buildSchema, printSchema } from 'graphql';
import { PUBLICADO, RAIZ } from '../ferramentas/caminhos.mjs';
import { comparar } from '../ferramentas/compatibilidade.mjs';
import { esquemaPublico } from '../ferramentas/composicao.mjs';
import { lerOperacoes } from '../ferramentas/operacoes.mjs';
import { textoDoSupergrafo } from './supergrafo.mjs';

const operacoes = await lerOperacoes();
const publicado = buildSchema(await readFile(PUBLICADO, 'utf8'));
const alterado = (de, para) => {
  const texto = printSchema(publicado);
  assert.ok(texto.includes(de), `o esquema não tem mais "${de}"`);
  return buildSchema(texto.replace(de, para));
};
let copia;

before(async () => {
  copia = await mkdtemp(path.join(os.tmpdir(), 'garagem-esquemas-'));
  for (const nome of ['anuncios', 'vendedores', 'precos', 'interacoes']) {
    const pasta = `subgrafo-${nome}/src/main/resources/graphql`;
    await cp(path.join(RAIZ, pasta), path.join(copia, pasta), { recursive: true });
  }
});
after(() => rm(copia, { recursive: true, force: true }));

test('campos internos não aparecem para os clientes', async () => {
  const anuncio = esquemaPublico(await textoDoSupergrafo()).getType('Anuncio').getFields();
  assert.equal(anuncio.codigoFipe, undefined);
  assert.equal(anuncio.placa, undefined);
  assert.ok(anuncio.precoReferencia);
});

test('T22: dois subgrafos com o mesmo campo, sem @shareable, não compõem', async () => {
  const arquivo = path.join(copia, 'subgrafo-vendedores/src/main/resources/graphql/vendedores.graphqls');
  const original = await readFile(arquivo, 'utf8');
  await writeFile(arquivo, `${original}\ntype Anuncio @key(fields: "id") { id: ID!  titulo: String! }\n`);
  await assert.rejects(textoDoSupergrafo(copia), /titulo/);
  await writeFile(arquivo, original);
  await assert.doesNotReject(textoDoSupergrafo(copia));
});

test('T21: remover campo usado por operação registrada', async () => {
  const { problemas } = await comparar(publicado, alterado('  quilometragem: Int!\n', ''), operacoes);
  assert.ok(problemas.some(p => p.includes('BuscaCelular')), problemas.join('\n'));
});

test('campo depreciado e sem uso pode sair; sem depreciar, não', async () => {
  const semKm = printSchema(publicado).replace(/ {2}km: Int @deprecated.*\n/, '');
  assert.notEqual(semKm, printSchema(publicado));
  assert.deepEqual((await comparar(publicado, buildSchema(semKm), operacoes)).problemas, []);
  assert.equal((await comparar(publicado, alterado('  opcionais: [String!]!\n', ''), [])).problemas.length, 1);
});

test('regras da seção 13', async () => {
  const problemas = async (de, para) => (await comparar(publicado, alterado(de, para), [])).problemas.length;
  assert.equal(await problemas('  titulo: String!\n', '  titulo: String!\n  subtitulo: String\n'), 0);
  assert.equal(await problemas('  titulo: String!\n', '  titulo: String\n'), 1);
  assert.equal(await problemas('  favoritado: Boolean\n', '  favoritado: Boolean!\n'), 0);
  assert.equal(await problemas('anuncio(id: ID!)', 'anuncio(id: ID!, loja: ID!)'), 1);
});
