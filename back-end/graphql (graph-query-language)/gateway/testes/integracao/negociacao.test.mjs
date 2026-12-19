import assert from 'node:assert/strict';
import { before, test } from 'node:test';
import { assinaturaChegar, ate, conectar, entrar, eventos, operacao, pedir } from './apoio.mjs';

const HB20 = 'an_7Hq2';
let larissa;
let loja;

const propor = async valor => (await pedir(operacao('EnviarProposta'),
  { token: larissa, variables: { input: { anuncioId: HB20, valor } } })).data.enviarProposta;
const responder = async (token, input) => (await pedir(operacao('ResponderProposta'),
  { token, variables: { input } })).data.responderProposta;
const mudarPreco = async novoPreco => (await pedir(
  'mutation($input: AlterarPrecoInput!) { alterarPreco(input: $input) { anuncio { id } erros { codigo } } }',
  { token: loja, variables: { input: { anuncioId: HB20, novoPreco } } })).data.alterarPreco.erros;

/** An interrupted run may leave a negotiation open or the lower price: both are undone first. */
async function recomecar() {
  const { data } = await pedir(`{ anuncio(id: "${HB20}") { preco propostas { id status } } }`, { token: loja });
  for (const { id, status } of data.anuncio.propostas) {
    if (status === 'ABERTA' || status === 'CONTRAPROPOSTA') {
      await responder(status === 'ABERTA' ? loja : larissa, { propostaId: id, acao: 'RECUSAR' });
    }
  }
  if (data.anuncio.preco !== '68900.00') {
    await mudarPreco('68900.00');
  }
}

before(async () => {
  [larissa, loja] = await Promise.all([entrar('larissa'), entrar('pampulha', 'garagem-painel')]);
  await recomecar();
});

test('seções 18.4 e 18.5: favorito, queda de preço, proposta, contraproposta e aceite', async () => {
  const favorito = await pedir(operacao('Favoritar'), { token: larissa, variables: { anuncioId: HB20 } });
  assert.deepEqual(favorito.data.favoritar.anuncio, { id: HB20, favoritado: true, totalFavoritos: 37 });

  const app = await conectar(larissa);
  const painel = await conectar(loja);
  const quedas = app.assinar(operacao('PrecoAlterado'));
  const recebidas = painel.assinar(operacao('PropostaRecebida'));
  await assinaturaChegar();
  try {
    assert.deepEqual(await mudarPreco('66900.00'), []);
    await ate(() => eventos(quedas).some(e => e.precoAlterado.precoNovo === '66900.00'), 3_000, 'queda do HB20');

    const { data } = await pedir(`{ anuncio(id: "${HB20}") { precoReferencia { diferencaPercentual }
      simularFinanciamento(entrada: "20000.00", parcelas: 48) { valorParcela valorFinanciado } } }`);
    assert.equal(data.anuncio.precoReferencia.diferencaPercentual, 6.04);
    assert.deepEqual(data.anuncio.simularFinanciamento, { valorParcela: '1464.43', valorFinanciado: '46900.00' });

    const baixa = await propor('45000.00');
    assert.equal(baixa.proposta, null);
    assert.deepEqual([baixa.erros[0].codigo, baixa.erros[0].campo], ['PROPOSTA_ABAIXO_DO_MINIMO', ['input', 'valor']]);

    const { proposta } = await propor('64000.00');
    assert.equal(proposta.status, 'ABERTA');
    await ate(() => eventos(recebidas).length > 0, 3_000, 'proposta no painel');
    assert.equal(eventos(recebidas)[0].propostaRecebida.id, proposta.id);
    assert.equal(eventos(recebidas)[0].propostaRecebida.anuncio.titulo, 'Hyundai HB20 1.0 Platinum Turbo Automático');

    const contra = await responder(loja, { propostaId: proposta.id, acao: 'CONTRAPROPOR', valor: '65500.00' });
    assert.deepEqual([contra.proposta.status, contra.proposta.valorContraproposta], ['CONTRAPROPOSTA', '65500.00']);
    const aceite = await responder(larissa, { propostaId: proposta.id, acao: 'ACEITAR' });
    assert.equal(aceite.proposta.status, 'ACEITA');
  } finally {
    app.fechar();
    painel.fechar();
    await recomecar();
  }
});
