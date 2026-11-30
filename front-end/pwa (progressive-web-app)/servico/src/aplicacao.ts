import express, { type ErrorRequestHandler } from 'express';
import { criarRotaCheckout, type DependenciasCheckout } from './rotas/checkout.js';
import { criarRotaWebhook, type DependenciasWebhook } from './rotas/webhook.js';

export type DependenciasAplicacao = DependenciasCheckout & DependenciasWebhook;

// Built apart from indice.ts so tests can exercise routes with fakes and
// without opening a fixed port.
export function criarAplicacao(dependencias: DependenciasAplicacao) {
  const aplicacao = express();
  aplicacao.disable('x-powered-by');

  aplicacao.get('/api/saude', (_pedido, resposta) => {
    resposta.json({ situacao: 'ok', pagamento: dependencias.stripe ? 'configurado' : 'sem-chave' });
  });

  aplicacao.use('/api/checkout', criarRotaCheckout(dependencias));
  aplicacao.use('/api/webhook', criarRotaWebhook(dependencias));

  aplicacao.use('/api', (_pedido, resposta) => {
    resposta.status(404).json({ erro: 'Rota não encontrada' });
  });

  const tratarErro: ErrorRequestHandler = (erro, _pedido, resposta, _proximo) => {
    console.error(erro);
    resposta.status(500).json({ erro: 'Erro interno' });
  };
  aplicacao.use(tratarErro);

  return aplicacao;
}
