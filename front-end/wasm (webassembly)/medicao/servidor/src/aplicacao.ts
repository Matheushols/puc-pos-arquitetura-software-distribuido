/*
 * Measurement harness for the third column: the conventional path, where the
 * image is uploaded, processed on a server and downloaded back.
 *
 * It is NOT part of the product. The editor never calls it; only the
 * measurement screen does, and only with its synthetic test image. It runs
 * the very same TypeScript functions as the browser, imported from the app,
 * so the comparison is about where the work happens, not about the code.
 */
import express, { type NextFunction, type Request, type Response } from 'express';
import { converterEmCinza } from '../../../app/src/operacoes/cinza.ts';
import { desfocar, RAIO_MAXIMO } from '../../../app/src/operacoes/desfocar.ts';
import { CORES_MAXIMAS, extrairPaleta } from '../../../app/src/operacoes/extrairPaleta.ts';

/** 12 MP in RGBA is 48 MB; the limit leaves room without inviting abuse. */
const LIMITE_CORPO = '64mb';

const OPERACOES = ['cinza', 'desfoque', 'paleta'] as const;
type Operacao = (typeof OPERACOES)[number];

interface Pedido {
  operacao: Operacao;
  largura: number;
  altura: number;
  raio: number;
  cores: number;
}

class PedidoInvalido extends Error {}

function lerInteiro(valor: unknown, minimo: number, maximo: number, nome: string): number {
  const numero = Number(valor);
  if (!Number.isInteger(numero) || numero < minimo || numero > maximo) {
    throw new PedidoInvalido(`Parâmetro ${nome} deve ser inteiro entre ${minimo} e ${maximo}.`);
  }
  return numero;
}

function lerPedido(requisicao: Request): Pedido {
  const operacao = requisicao.params.operacao as Operacao;
  if (!OPERACOES.includes(operacao)) throw new PedidoInvalido(`Operação desconhecida: ${operacao}.`);
  return {
    operacao,
    largura: lerInteiro(requisicao.query.largura, 1, 10_000, 'largura'),
    altura: lerInteiro(requisicao.query.altura, 1, 10_000, 'altura'),
    raio: lerInteiro(requisicao.query.raio ?? 8, 1, RAIO_MAXIMO, 'raio'),
    cores: lerInteiro(requisicao.query.cores ?? 8, 2, CORES_MAXIMAS, 'cores'),
  };
}

function lerPixels(requisicao: Request, { largura, altura }: Pedido): Uint8ClampedArray {
  const corpo: unknown = requisicao.body;
  if (!Buffer.isBuffer(corpo) || corpo.length !== largura * altura * 4) {
    throw new PedidoInvalido('O corpo deve ter exatamente largura × altura × 4 bytes RGBA.');
  }
  return new Uint8ClampedArray(corpo.buffer, corpo.byteOffset, corpo.length);
}

/** Lets the measurement page, served from another port, call in and read the timing. */
function permitirOrigemCruzada(_requisicao: Request, resposta: Response, proximo: NextFunction) {
  resposta.set({
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Expose-Headers': 'Server-Timing',
    'Timing-Allow-Origin': '*',
  });
  proximo();
}

export function criarAplicacao() {
  const aplicacao = express();
  aplicacao.disable('x-powered-by');
  aplicacao.use(permitirOrigemCruzada);
  aplicacao.options('/{*caminho}', (_requisicao, resposta) => resposta.sendStatus(204));

  aplicacao.get('/saude', (_requisicao, resposta) => {
    resposta.json({ ok: true });
  });

  aplicacao.post(
    '/processar/:operacao',
    express.raw({ type: 'application/octet-stream', limit: LIMITE_CORPO }),
    (requisicao, resposta) => {
      const pedido = lerPedido(requisicao);
      const pixels = lerPixels(requisicao, pedido);

      const inicio = performance.now();
      const paleta = executar(pedido, pixels);
      const calculoMs = performance.now() - inicio;

      // The client splits its total into computation and network with this.
      resposta.set('Server-Timing', `calculo;dur=${calculoMs.toFixed(3)}`);
      if (paleta) {
        resposta.json({ paleta: Array.from(paleta) });
        return;
      }
      resposta.type('application/octet-stream').send(Buffer.from(pixels.buffer, pixels.byteOffset, pixels.length));
    },
  );

  aplicacao.use((erro: unknown, _requisicao: Request, resposta: Response, proximo: NextFunction) => {
    if (resposta.headersSent) return proximo(erro);
    if (erro instanceof PedidoInvalido) {
      resposta.status(400).json({ erro: erro.message });
      return;
    }
    const status = (erro as { status?: number }).status ?? 500;
    resposta.status(status).json({ erro: status === 413 ? 'Imagem grande demais.' : 'Falha ao processar.' });
  });

  return aplicacao;
}

function executar({ operacao, largura, altura, raio, cores }: Pedido, pixels: Uint8ClampedArray): Uint32Array | null {
  switch (operacao) {
    case 'cinza':
      converterEmCinza(pixels);
      return null;
    case 'desfoque':
      desfocar(pixels, largura, altura, raio);
      return null;
    case 'paleta':
      return extrairPaleta(pixels, cores);
  }
}
