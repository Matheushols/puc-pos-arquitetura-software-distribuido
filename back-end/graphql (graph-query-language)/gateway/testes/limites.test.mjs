import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parse } from 'graphql';
import { lerOperacoes } from '../ferramentas/operacoes.mjs';
import { medir } from '../plugins/custo.ts';
import { avaliar } from '../plugins/limites.ts';
import { supergrafo } from './supergrafo.mjs';

const schema = await supergrafo();
const LIMITES = { custo: 1000, profundidade: 8, apelidos: 15 };
const operacoes = Object.fromEntries((await lerOperacoes()).map(({ nome, texto }) => [nome, texto]));

function medirTexto(texto, variaveis = {}) {
  const documento = parse(texto);
  const operacao = documento.definitions.find(d => d.kind === 'OperationDefinition');
  const fragmentos = Object.fromEntries(documento.definitions
    .filter(d => d.kind === 'FragmentDefinition').map(d => [d.name.value, d]));
  return medir(schema, operacao, fragmentos, variaveis);
}
const avaliarTexto = (texto, variableValues) => avaliar({ schema, document: parse(texto), variableValues }, LIMITES);
const codigo = avaliacao => avaliacao.recusa?.extensions.code;

const PROFUNDA = `{ anuncios(first: 50) { edges { node { vendedor { anuncios(first: 50) { edges { node {
  vendedor { anuncios(first: 50) { edges { node { titulo } } } } } } } } } } } }`;
const LARGA = '{ anuncios(first: 100) { edges { node { fotos(first: 50) { url } } } } }';

test('custos da especificação', () => {
  assert.deepEqual(medirTexto('{ anuncios(first: 20) { edges { node { titulo fotoCapa { url } vendedor { nome } } } } }'),
    { custo: 60, profundidade: 5 });
  assert.equal(medirTexto(operacoes.PaginaAnuncio).custo, 26);
  // with the price badge, the registered search has one more object per ad
  assert.deepEqual(medirTexto(operacoes.BuscaCelular), { custo: 80, profundidade: 5 });
});

test('T14: profundidade 12 é recusada antes do custo', () => {
  assert.deepEqual(medirTexto(PROFUNDA), { custo: 130_100, profundidade: 12 });
  assert.equal(codigo(avaliarTexto(PROFUNDA)), 'MAX_DEPTH_EXCEEDED');
});

test('T15: consulta rasa e larga é recusada pelo custo', () => {
  assert.deepEqual(medirTexto(LARGA), { custo: 5100, profundidade: 5 });
  assert.equal(codigo(avaliarTexto(LARGA)), 'COST_ESTIMATED_TOO_EXPENSIVE');
});

test('o tamanho da página vem da variável, do padrão dela ou do esquema', () => {
  const busca = 'query($n: Int = 30) { anuncios(first: $n) { edges { node { titulo } } } }';
  assert.equal(avaliarTexto(busca, { n: 100 }).custo, 100);
  assert.equal(avaliarTexto(busca, {}).custo, 30);
  assert.equal(avaliarTexto('{ anuncios { edges { node { titulo } } } }', {}).custo, 20);
  assert.equal(avaliarTexto(busca, { n: null }).custo, 100);
  assert.equal(codigo(avaliarTexto(busca, { n: 5000 })), 'COST_ESTIMATED_TOO_EXPENSIVE');
});

test('fragmentos contam como se estivessem no lugar deles', () => {
  assert.deepEqual(medirTexto(`{ anuncios(first: 100) { ...Pagina } }
    fragment Pagina on AnuncioConnection { edges { node { ...Cartao } } }
    fragment Cartao on Anuncio { ... on Anuncio { fotos(first: 50) { url } } }`), { custo: 5100, profundidade: 5 });
});

test('fragmentos que se multiplicam não travam o cálculo', () => {
  const niveis = 60;
  const fragmentos = Array.from({ length: niveis }, (_, i) => `fragment F${i} on Anuncio { ${
    i === niveis - 1 ? 'fotoCapa { url }' : `...F${i + 1} ... on Anuncio { ...F${i + 1} }`} }`);
  const inicio = performance.now();
  assert.equal(codigo(avaliarTexto(`{ anuncio(id: "an_1") { ...F0 } } ${fragmentos.join(' ')}`)),
    'COST_ESTIMATED_TOO_EXPENSIVE');
  assert.ok(performance.now() - inicio < 500);
});

test('mais de 15 apelidos', () => {
  const com = total => `{ ${Array.from({ length: total }, (_, i) => `a${i}: anuncio(id: "an_1") { id }`).join(' ')} }`;
  assert.equal(codigo(avaliarTexto(com(15))), undefined);
  assert.equal(codigo(avaliarTexto(com(16))), 'MAX_ALIASES_EXCEEDED');
});

test('todas as operações registradas cabem nos limites', () => {
  for (const [nome, texto] of Object.entries(operacoes)) {
    const { operacao, fragmentos } = { operacao: parse(texto).definitions[0], fragmentos: {} };
    const { custo, profundidade } = medir(schema, operacao, fragmentos, {});
    assert.ok(custo <= LIMITES.custo && profundidade <= LIMITES.profundidade, nome);
  }
});
