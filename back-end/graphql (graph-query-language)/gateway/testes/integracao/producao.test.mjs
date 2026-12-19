import assert from 'node:assert/strict';
import { before, test } from 'node:test';
import { codigos, conectar, documento, entrar, FILTRO, operacao, pedir, PRODUCAO } from './apoio.mjs';

const CATALOGO = '{ anuncios { totalCount } }';
const painel = { 'x-cliente': 'painel-lojista' };
let larissa;
let loja;
before(async () => {
  [larissa, loja] = await Promise.all([entrar('larissa'), entrar('pampulha', 'garagem-painel')]);
});

test('T16: texto livre de cliente público é recusado, e a consulta registrada passa', async () => {
  const livre = await pedir(CATALOGO, { url: PRODUCAO });
  assert.equal(livre.status, 400);
  assert.deepEqual(codigos(livre), ['PERSISTED_DOCUMENT_NOT_FOUND']);
  const registrada = await pedir(null,
    { url: PRODUCAO, documentId: documento('BuscaCelular'), variables: { filtro: FILTRO } });
  assert.equal(registrada.data.anuncios.edges.length, 20);
  assert.equal(registrada.extensions?.custo, undefined);
});

test('o painel aceita texto livre, com os mesmos limites', async () => {
  const semToken = await pedir(CATALOGO, { url: PRODUCAO, cabecalhos: painel });
  assert.deepEqual(codigos(semToken), ['PERSISTED_DOCUMENT_NOT_FOUND']);
  const doApp = await pedir(CATALOGO, { url: PRODUCAO, cabecalhos: painel, token: larissa });
  assert.deepEqual(codigos(doApp), ['PERSISTED_DOCUMENT_NOT_FOUND']);
  const doPainel = await pedir(CATALOGO, { url: PRODUCAO, cabecalhos: painel, token: loja });
  assert.ok(doPainel.data.anuncios.totalCount > 0);
  const larga = await pedir('{ anuncios(first: 100) { edges { node { fotos(first: 50) { url } } } } }',
    { url: PRODUCAO, cabecalhos: painel, token: loja });
  assert.deepEqual(codigos(larga), ['COST_ESTIMATED_TOO_EXPENSIVE']);
});

test('T17: sem introspecção e sem sugestões de campo', async () => {
  const opcoes = { url: PRODUCAO, cabecalhos: painel, token: loja };
  const introspeccao = await pedir('{ __schema { types { name } } }', opcoes);
  assert.equal(introspeccao.status, 400);
  assert.equal(introspeccao.data, undefined);
  const errada = await pedir('{ anuncio(id: "an_7Hq2") { titul } }', opcoes);
  assert.equal(errada.status, 400);
  assert.doesNotMatch(JSON.stringify(errada.errors), /did you mean|titulo/i);
});

test('WebSocket também só aceita o que está registrado', async () => {
  const registrada = await conectar(larissa, PRODUCAO);
  const mensagens = registrada.assinar(operacao('PrecoAlterado'));
  const livre = await conectar(larissa, PRODUCAO);
  livre.assinar('subscription { precoAlterado { precoNovo } }');
  assert.equal(await livre.encerramento, 4500);
  assert.equal(mensagens.filter(m => m.type === 'error').length, 0);
  registrada.fechar();
});

test('acima de 120 operações por minuto, 429', async () => {
  const bruno = await entrar('bruno');
  // the exact count is in the unit test: here an earlier run may have spent part of the quota, or the minute may turn
  for (let enviadas = 1; enviadas <= 241; enviadas++) {
    const resposta = await pedir(null, { url: PRODUCAO, documentId: 'sha256:qualquer', token: bruno });
    if (resposta.status === 429) {
      assert.deepEqual(codigos(resposta), ['RATE_LIMITED']);
      assert.ok(Number(resposta.cabecalhos.get('retry-after')) > 0);
      return;
    }
  }
  assert.fail('o limite não foi aplicado');
});
