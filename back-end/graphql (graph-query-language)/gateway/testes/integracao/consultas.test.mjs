import assert from 'node:assert/strict';
import { before, test } from 'node:test';
import { setTimeout as esperar } from 'node:timers/promises';
import {
  assinaturaChegar, ate, codigos, compose, conectar, consultasSql, documento, entrar, eventos, FILTRO, operacao, pedir,
} from './apoio.mjs';

let larissa;
let pampulha;
let savassi;
before(async () => {
  [larissa, pampulha, savassi] = await Promise.all(
    [entrar('larissa'), entrar('pampulha', 'garagem-painel'), entrar('savassi', 'garagem-painel')]);
});

const mudarPreco = (anuncioId, novoPreco, token = pampulha) => pedir(
  'mutation($input: AlterarPrecoInput!) { alterarPreco(input: $input) { anuncio { id preco } erros { codigo } } }',
  { token, variables: { input: { anuncioId, novoPreco } } });

test('T01 e T02: a busca do celular faz 3 consultas SQL', async () => {
  const resposta = await pedir(operacao('BuscaCelular'), { token: larissa, variables: { filtro: FILTRO } });
  const anuncios = resposta.data.anuncios.edges.map(e => e.node);
  assert.equal(anuncios.length, 20);
  assert.equal(new Set(anuncios.map(a => a.vendedor.nome)).size, 9);
  assert.equal(resposta.errors, undefined);
  assert.equal(anuncios.find(a => a.id === 'an_7Hq2').precoReferencia.abaixoDaFipe, true);
  assert.deepEqual(await consultasSql(resposta.rastro), { anuncios: [2], vendedores: [1] });
});

test('seção 18.3: a página do anúncio, com custo 26', async () => {
  const { data, errors, extensions } = await pedir(operacao('PaginaAnuncio'),
    { token: larissa, variables: { id: 'an_7Hq2' } });
  assert.equal(errors, undefined);
  assert.equal(extensions.custo.estimado, 26);
  assert.equal(data.anuncio.vendedor.telefone, '(31) 3555-0101');
  assert.deepEqual(data.anuncio.precoReferencia,
    { valor: '71200.00', mesReferencia: '03/2027', diferencaPercentual: 3.23, abaixoDaFipe: true });
  assert.deepEqual(data.anuncio.simularFinanciamento,
    { valorParcela: '1526.88', taxaMensal: 1.79, totalPago: '73290.03' });
});

test('T11: telefone sem login vem nulo e o resto da página aparece', async () => {
  const { status, data, errors } = await pedir(operacao('PaginaAnuncio'), { variables: { id: 'an_7Hq2' } });
  assert.equal(status, 200);
  assert.equal(data.anuncio.vendedor.telefone, null);
  assert.equal(data.anuncio.vendedor.nome, 'Auto Center Pampulha');
  assert.deepEqual(errors.map(e => [e.path.join('.'), e.extensions.code]),
    [['anuncio.vendedor.telefone', 'UNAUTHENTICATED'], ['anuncio.favoritado', 'UNAUTHENTICATED']]);
});

test('T12: propostas só para o dono', async () => {
  const consulta = '{ anuncio(id: "an_7Hq2") { titulo propostas { valor } } }';
  const deOutro = await pedir(consulta, { token: savassi });
  assert.equal(deOutro.status, 200);
  assert.equal(deOutro.data.anuncio.propostas, null);
  assert.ok(deOutro.data.anuncio.titulo);
  assert.deepEqual(codigos(deOutro), ['FORBIDDEN']);
  assert.ok(Array.isArray((await pedir(consulta, { token: pampulha })).data.anuncio.propostas));
});

test('quem manda cabeçalhos internos de fora continua sendo visitante', async () => {
  const resposta = await pedir('{ anuncio(id: "an_7Hq2") { id totalFavoritos favoritado propostas { valor } } }', {
    cabecalhos: {
      'x-garagem-usuario': '10000000-0000-4000-8000-000000000101', 'x-garagem-papeis': 'moderador',
      'x-garagem-vendedor': '00000000-0000-4000-8000-000000000101',
    },
  });
  assert.deepEqual(codigos(resposta), ['UNAUTHENTICATED', 'UNAUTHENTICATED']);
  assert.equal(resposta.data.anuncio.propostas, null);
});

test('só a moderação suspende', async () => {
  const suspender = token => pedir(
    'mutation { suspenderAnuncio(input: { anuncioId: "an_7HqN" }) { anuncio { status } erros { codigo } } }', { token });
  assert.deepEqual(codigos(await suspender(larissa)), ['FORBIDDEN']);
  assert.equal((await suspender()).status, 401);
  const helena = await entrar('helena');
  assert.equal((await suspender(helena)).data.suspenderAnuncio.anuncio.status, 'SUSPENSO');
  const liberado = await pedir('mutation { liberarAnuncio(input: { anuncioId: "an_7HqN" }) { anuncio { status } } }',
    { token: helena });
  assert.equal(liberado.data.liberarAnuncio.anuncio.status, 'ATIVO');
});

test('T14 e T15: consultas abusivas são recusadas sem nenhum SQL', async () => {
  const profunda = await pedir(`{ anuncios(first: 50) { edges { node { vendedor { anuncios(first: 50) { edges { node {
    vendedor { anuncios(first: 50) { edges { node { titulo } } } } } } } } } } } }`);
  assert.equal(profunda.status, 400);
  assert.deepEqual(codigos(profunda), ['MAX_DEPTH_EXCEEDED']);
  const larga = await pedir('{ anuncios(first: 100) { edges { node { fotos(first: 50) { url } } } } }');
  assert.equal(larga.status, 400);
  assert.deepEqual(codigos(larga), ['COST_ESTIMATED_TOO_EXPENSIVE']);
  assert.deepEqual(await consultasSql(profunda.rastro), {});
  assert.deepEqual(await consultasSql(larga.rastro), {});
});

test('T23 e T24: busca pública repetida vem do cache, a logada não, e a mutation invalida', async () => {
  // a filter of its own, so that no earlier run left it in the cache
  const filtro = { ...FILTRO, precoMaximo: `${70_000 + (Date.now() % 900)}.00` };
  const buscar = token => pedir(operacao('BuscaCelular'), { variables: { filtro }, token });
  const primeira = await buscar();
  const segunda = await buscar();
  assert.deepEqual(segunda.data, primeira.data);
  assert.deepEqual(await consultasSql(primeira.rastro), { anuncios: [2], vendedores: [1] });
  assert.deepEqual(await consultasSql(segunda.rastro), {});
  assert.deepEqual(await consultasSql((await buscar(larissa)).rastro), { anuncios: [2], vendedores: [1] });

  const preco = resposta => resposta.data.anuncios.edges.find(e => e.node.id === 'an_7Hq8').node.preco;
  const original = preco(primeira);
  try {
    assert.equal((await mudarPreco('an_7Hq8', '68100.00')).data.alterarPreco.anuncio.preco, '68100.00');
    assert.equal(preco(await buscar()), '68100.00');
  } finally {
    await mudarPreco('an_7Hq8', original);
  }
});

test('consulta registrada por GET pode ficar na CDN; as outras, não', async () => {
  const parametros = new URLSearchParams(
    { documentId: documento('BuscaCelular'), variables: JSON.stringify({ filtro: FILTRO }) });
  const url = `http://localhost:4000/graphql?${parametros}`;
  const publica = await fetch(url);
  assert.equal(publica.headers.get('cache-control'), 'public, max-age=60');
  assert.equal((await publica.json()).data.anuncios.edges.length, 20);
  const logada = await fetch(url, { headers: { authorization: `Bearer ${larissa}` } });
  assert.equal(logada.headers.get('cache-control'), 'no-store');
  assert.equal((await pedir('{ __typename }')).cabecalhos.get('cache-control'), 'no-store');
});

test('token inválido é recusado por inteiro', async () => {
  const resposta = await pedir('{ __typename }', { token: `${larissa.slice(0, -6)}AAAAAA` });
  assert.equal(resposta.status, 401);
  assert.deepEqual(codigos(resposta), ['UNAUTHENTICATED']);
});

test('T18 e T19: a queda chega em até 3 s, e o aumento não avisa', async t => {
  await pedir(operacao('Favoritar'), { token: larissa, variables: { anuncioId: 'an_7Hq3' } });
  const conexao = await conectar(larissa);
  const mensagens = conexao.assinar(operacao('PrecoAlterado'));
  await esperar(4_000); // longer than the deadline of the queries, which does not apply to it
  const anteriores = eventos(mensagens).length; // drops of earlier runs, missed while disconnected
  const novos = () => eventos(mensagens).slice(anteriores).map(e => e.precoAlterado);
  try {
    await mudarPreco('an_7Hq3', '69600.00', savassi);
    const inicio = Date.now();
    await mudarPreco('an_7Hq3', '69000.00', savassi);
    await ate(() => novos().length > 0, 3_000, 'evento de queda de preço');
    t.diagnostic(`queda de preço entregue em ${Date.now() - inicio} ms`);
    const [{ alteradoEm, ...evento }, ...outros] = novos();
    assert.deepEqual(evento, {
      anuncio: { id: 'an_7Hq3', titulo: 'Hyundai HB20 1.0 Comfort Turbo Automático' },
      precoAnterior: '69600.00', precoNovo: '69000.00',
    });
    assert.ok(Date.parse(alteradoEm));
    assert.deepEqual(outros, []);
  } finally {
    await mudarPreco('an_7Hq3', '69500.00', savassi);
    conexao.fechar();
  }
});

test('a mesma assinatura por SSE', async () => {
  await pedir(operacao('Favoritar'), { token: larissa, variables: { anuncioId: 'an_7HqE' } });
  const cancelar = new AbortController();
  const resposta = await fetch('http://localhost:4000/graphql', {
    method: 'POST', signal: cancelar.signal,
    headers: { 'content-type': 'application/json', accept: 'text/event-stream', authorization: `Bearer ${larissa}` },
    body: JSON.stringify({ documentId: documento('PrecoAlterado') }),
  });
  let texto = '';
  const leitura = (async () => {
    for await (const pedaco of resposta.body) {
      texto += Buffer.from(pedaco).toString();
    }
  })().catch(() => {});
  await assinaturaChegar();
  try {
    await mudarPreco('an_7HqE', '54000.00', savassi);
    await ate(() => texto.includes('"precoNovo":"54000.00"'), 3_000, 'evento por SSE');
  } finally {
    await mudarPreco('an_7HqE', '54900.00', savassi);
    cancelar.abort();
    await leitura;
  }
});

test('por WebSocket: sem login é recusado, cinco assinaturas no máximo e nada de consultas', async () => {
  const recusa = async (conexao, texto, codigo) => {
    const mensagens = conexao.assinar(texto);
    await ate(() => JSON.stringify(mensagens).includes(codigo), 3_000, codigo);
  };
  const semLogin = await conectar();
  await recusa(semLogin, operacao('PrecoAlterado'), 'UNAUTHENTICATED');
  semLogin.fechar();

  const conexao = await conectar(larissa);
  Array.from({ length: 5 }, () => conexao.assinar(operacao('PrecoAlterado')));
  await recusa(conexao, operacao('PrecoAlterado'), 'SUBSCRIPTION_LIMIT_EXCEEDED');
  await recusa(conexao, '{ anuncio(id: "an_7Hq2") { titulo } }', 'BAD_REQUEST');
  conexao.fechar();
});

test('T13: com o Preços parado, a busca responde sem o selo', async () => {
  await compose('stop', '-t', '2', 'precos');
  try {
    const { status, data, errors } = await pedir(operacao('BuscaCelular'),
      { token: larissa, variables: { filtro: FILTRO } });
    assert.equal(status, 200);
    assert.equal(data.anuncios.edges.length, 20);
    assert.ok(data.anuncios.edges.every(e => e.node.precoReferencia === null && e.node.vendedor.nome));
    const { message, path, extensions } = errors[0];
    assert.deepEqual({ message, path, extensions }, {
      message: 'Serviço de preços indisponível', path: ['anuncios', 'edges', 0, 'node', 'precoReferencia'],
      extensions: { code: 'SUBGRAFO_INDISPONIVEL', subgrafo: 'precos' },
    });
  } finally {
    await compose('up', '-d', '--wait', '--no-deps', 'precos');
  }
});

test('T20: queda de preço com o Interações parado é entregue depois', async () => {
  await pedir(operacao('Favoritar'), { token: larissa, variables: { anuncioId: 'an_7HqI' } });
  await compose('stop', '-t', '5', 'interacoes');
  try {
    assert.deepEqual((await mudarPreco('an_7HqI', '66000.00')).data.alterarPreco.erros, []);
  } finally {
    await compose('up', '-d', '--wait', '--no-deps', 'interacoes');
  }
  const conexao = await conectar(larissa);
  const mensagens = conexao.assinar(operacao('PrecoAlterado'));
  try {
    await ate(() => eventos(mensagens).some(e => e.precoAlterado.precoNovo === '66000.00'), 10_000, 'evento perdido');
  } finally {
    await mudarPreco('an_7HqI', '67500.00');
    conexao.fechar();
  }
});
