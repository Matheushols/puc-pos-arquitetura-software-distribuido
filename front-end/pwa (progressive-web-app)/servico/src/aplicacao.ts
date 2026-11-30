import express, { type ErrorRequestHandler } from 'express';

// Built apart from indice.ts so tests can exercise routes without opening a
// port.
export function criarAplicacao() {
  const aplicacao = express();
  aplicacao.disable('x-powered-by');

  aplicacao.get('/api/saude', (_pedido, resposta) => {
    resposta.json({ situacao: 'ok' });
  });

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
