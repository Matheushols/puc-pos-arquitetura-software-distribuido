import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { GraphQLError } from 'graphql';
import { DOCUMENTOS } from '../ferramentas/caminhos.mjs';
import { limitarAssinaturas } from '../plugins/assinaturas.ts';
import { cacheDeRespostas } from '../plugins/cache.ts';
import { documentosRegistrados, identificador } from '../plugins/documentos.ts';
import { comErrosTraduzidos, recusarCampo, semMarcasDoCache, traduzir } from '../plugins/erros.ts';
import { autorizacaoPorCampo, identidadeDe } from '../plugins/identidade.ts';
import { JanelaFixa, limitarTaxa } from '../plugins/taxa.ts';

const registrados = JSON.parse(await readFile(DOCUMENTOS, 'utf8'));
const NAO_REGISTRADO = 'PERSISTED_DOCUMENT_NOT_FOUND';
const comCodigo = codigo => e => e.extensions.code === codigo;

function enviar(plugin, params, { cabecalhos = {}, jwt, url = 'http://garagem/graphql' } = {}) {
  let recebido = params;
  plugin.onParams({
    params, request: new Request(url, { headers: cabecalhos }), context: { jwt },
    setParams: novos => (recebido = novos),
  });
  return recebido;
}

test('o hash não depende da formatação', () => {
  assert.equal(identificador('{ a }'), identificador('query {\n  a # comentário\n}'));
  for (const [id, texto] of Object.entries(registrados)) {
    assert.equal(identificador(texto), id);
  }
});

test('T16: em produção só entram consultas registradas', () => {
  const plugin = documentosRegistrados(registrados, { textoLivre: false });
  const [id, texto] = Object.entries(registrados)[0];
  assert.deepEqual(enviar(plugin, { documentId: id, variables: { a: 1 } }), { query: texto, variables: { a: 1 } });
  assert.equal(enviar(plugin, {}, { url: `http://garagem/graphql?documentId=${id}` }).query, texto);
  assert.throws(() => enviar(plugin, { documentId: 'sha256:nada' }), comCodigo(NAO_REGISTRADO));
  assert.throws(() => enviar(plugin, { documentId: 'constructor' }), comCodigo(NAO_REGISTRADO));
  assert.throws(() => enviar(plugin, { query: '{ __typename }' }), comCodigo(NAO_REGISTRADO));
});

test('o cabeçalho do painel só vale com o token do painel', () => {
  const plugin = documentosRegistrados(registrados, { textoLivre: false });
  const cabecalhos = { 'x-cliente': 'painel-lojista' };
  const livre = { query: '{ __typename }' };
  assert.throws(() => enviar(plugin, livre, { cabecalhos }), comCodigo(NAO_REGISTRADO));
  assert.throws(() => enviar(plugin, livre, { cabecalhos, jwt: { payload: { azp: 'garagem-app' } } }), comCodigo(NAO_REGISTRADO));
  assert.equal(enviar(plugin, livre, { cabecalhos, jwt: { payload: { azp: 'garagem-painel' } } }), livre);
});

test('limite de taxa por usuário, e por endereço para visitantes', () => {
  const plugin = limitarTaxa(2);
  const pedir = (ip, sub, encaminhado) => plugin.onParams({ context: {
    req: { socket: { remoteAddress: ip }, headers: { 'x-forwarded-for': encaminhado } },
    jwt: sub && { payload: { sub } },
  } });
  pedir('10.0.0.1');
  pedir('10.0.0.1', undefined, '1.1.1.1');
  assert.throws(() => pedir('10.0.0.1', undefined, '2.2.2.2'), e =>
    e.extensions.code === 'RATE_LIMITED' && e.extensions.http.status === 429 && !!e.extensions.http.headers['retry-after']);
  pedir('10.0.0.1', 'larissa');
  pedir('10.0.0.2');
});

test('a janela reinicia depois de um minuto', () => {
  let agora = 1_000_000;
  const janela = new JanelaFixa(1, () => agora);
  assert.equal(janela.contar('a'), 0);
  agora += 20_000;
  assert.equal(janela.contar('a'), 40);
  agora += 40_000;
  assert.equal(janela.contar('a'), 0);
});

test('erro de transporte não expõe endereço, pedido nem causa', () => {
  const caminho = ['anuncio', 'precoReferencia'];
  const daRede = new GraphQLError('getaddrinfo ENOTFOUND precos', {
    path: caminho, extensions: { code: 'DOWNSTREAM_SERVICE_ERROR', serviceName: 'precos' },
  });
  const doPrazo = new GraphQLError('The operation was aborted due to timeout', {
    path: caminho, extensions: { code: 'TIMEOUT_ERROR', request: { url: 'http://precos:8080/graphql', body: '{}' } },
  });
  for (const original of [daRede, doPrazo]) {
    const { message, path, extensions } = traduzir(original);
    assert.equal(message, 'Serviço de preços indisponível');
    assert.deepEqual(path, caminho);
    assert.deepEqual({ ...extensions }, { code: 'SUBGRAFO_INDISPONIVEL', subgrafo: 'precos' });
  }
});

test('401 só quando a operação inteira foi recusada', () => {
  const semLogin = caminho => ({ errors: [recusarCampo('UNAUTHENTICATED', 'x', {}, caminho)] });
  const status = (data, ...caminho) => comErrosTraduzidos({ ...semLogin(caminho), data }).errors[0].extensions.http?.status;
  assert.equal(status({}, 'meusFavoritos'), 401);
  assert.equal(status({ anuncio: null }, 'anuncio', 'favoritado'), undefined);
  assert.equal(status({ anuncio: { titulo: 'HB20' } }, 'anuncio', 'favoritado'), undefined);
});

test('campo recusado vira nulo em cada item, e um pai nulo continua nulo', () => {
  const recusar = (data, ...caminho) => comErrosTraduzidos({ data, errors: [recusarCampo('UNAUTHENTICATED', 'x', {}, caminho)] });
  const lista = recusar({ anuncios: { edges: [{ node: { id: 1 } }, { node: { id: 2 } }] } },
    '@', 'anuncios', 'edges', 'node', '@', 'propostas');
  assert.deepEqual(lista.data.anuncios.edges.map(e => e.node), [{ id: 1, propostas: null }, { id: 2, propostas: null }]);
  assert.deepEqual(lista.errors[0].path, ['anuncios', 'edges', 'node', 'propostas']);
  assert.deepEqual({ ...lista.errors[0].extensions }, { code: 'UNAUTHENTICATED' });
  assert.deepEqual(recusar({ anuncio: null }, 'anuncio', 'favoritado').data, { anuncio: null });
  assert.deepEqual(recusar({}, 'anuncio', 'favoritado').data, { anuncio: { favoritado: null } });
});

test('marcas do plugin de cache saem do resultado', () => {
  assert.deepEqual(semMarcasDoCache({ __responseCacheTypeName: 'M', a: [{ __responseCacheId: 1, b: null }] }),
    { a: [{ b: null }] });
});

test('papéis do token', () => {
  const payload = { sub: 'u1', vendedor_id: 'v1', realm_access: { roles: ['lojista', 'comprador'] } };
  assert.deepEqual(identidadeDe(payload), { id: 'u1', papeis: 'lojista,comprador', vendedor: 'v1' });
  assert.deepEqual(identidadeDe(undefined), { id: '', papeis: '', vendedor: '' });
  const conferir = (...papeis) => autorizacaoPorCampo.validateUser({
    executionArgs: { contextValue: papeis.length ? { jwt: { payload: { sub: 'u1', realm_access: { roles: papeis } } } } : {} },
    fieldScopes: [['moderador']], fieldNode: {}, path: ['suspenderAnuncio'],
  })?.extensions.code;
  assert.equal(conferir(), 'UNAUTHENTICATED');
  assert.equal(conferir('lojista'), 'FORBIDDEN');
  assert.equal(conferir('moderador'), undefined);
});

test('T24: usuário logado não usa o cache compartilhado, mas a mutation dele invalida', () => {
  const usa = contexto => cacheDeRespostas.enabled(undefined, contexto);
  const query = { query: '{ anuncios { totalCount } }' };
  const mutation = { query: 'mutation { favoritar(anuncioId: "an_1") { erros { codigo } } }' };
  assert.equal(usa({ params: query }), true);
  assert.equal(usa({ params: query, jwt: {} }), false);
  assert.equal(usa({ params: mutation, jwt: {} }), true);
  assert.equal(usa({ jwt: {} }), false);
});

test('cinco assinaturas por conexão, e encerrar uma libera a vaga', () => {
  const plugin = limitarAssinaturas(5);
  const abrir = socket => {
    let recusa;
    const ganchos = plugin.onSubscribe({
      args: { contextValue: { socket } }, setResultAndStopExecution: resultado => (recusa = resultado.errors[0]),
    });
    const fluxo = ganchos?.onSubscribeResult({ result: { [Symbol.asyncIterator]() {} } });
    return { codigo: recusa?.extensions.code, encerrar: fluxo?.onEnd };
  };
  const conexao = {};
  const abertas = Array.from({ length: 5 }, () => abrir(conexao));
  assert.ok(abertas.every(a => a.codigo === undefined));
  assert.equal(abrir(conexao).codigo, 'SUBSCRIPTION_LIMIT_EXCEEDED');
  assert.equal(abrir({}).codigo, undefined);
  abertas[0].encerrar();
  abertas[0].encerrar();
  assert.equal(abrir(conexao).codigo, undefined);
  assert.equal(abrir(conexao).codigo, 'SUBSCRIPTION_LIMIT_EXCEEDED');
});
