import type { AddressInfo } from 'node:net';
import type { Server } from 'node:http';
import Stripe from 'stripe';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { criarAplicacao } from './aplicacao.js';

const SEGREDO = 'whsec_teste_local';
// Signature checks are local HMAC math; this key never reaches the network.
const stripe = new Stripe('sk_test_somente_para_assinatura');

const EVENTO = JSON.stringify({
  id: 'evt_teste',
  object: 'event',
  type: 'checkout.session.completed',
  data: {
    object: {
      id: 'cs_test_123',
      object: 'checkout.session',
      payment_status: 'paid',
      amount_total: 199_999,
      metadata: { itens: '78x1' },
    },
  },
});

let servidor: Server | null = null;

async function subir() {
  const aplicacao = criarAplicacao({
    stripe,
    segredoWebhook: SEGREDO,
    enderecoApp: 'http://localhost:4173',
    buscarProduto: async () => null,
  });
  servidor = await new Promise<Server>((resolver) => {
    const novo = aplicacao.listen(0, () => resolver(novo));
  });
  return `http://localhost:${(servidor.address() as AddressInfo).port}/api/webhook`;
}

function enviar(endereco: string, assinatura: string) {
  return fetch(endereco, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'Stripe-Signature': assinatura },
    body: EVENTO,
  });
}

afterEach(() => {
  servidor?.close();
  servidor = null;
  vi.restoreAllMocks();
});

describe('POST /api/webhook', () => {
  it('aceita evento com assinatura valida e registra o pedido pago', async () => {
    const registro = vi.spyOn(console, 'info').mockImplementation(() => undefined);
    const endereco = await subir();
    const assinatura = stripe.webhooks.generateTestHeaderString({ payload: EVENTO, secret: SEGREDO });

    const resposta = await enviar(endereco, assinatura);

    expect(resposta.status).toBe(200);
    expect(registro).toHaveBeenCalledWith(expect.stringContaining('Pedido pago: sessão cs_test_123'));
  });

  it('recusa evento forjado com assinatura de outro segredo', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const endereco = await subir();
    const assinatura = stripe.webhooks.generateTestHeaderString({ payload: EVENTO, secret: 'whsec_falso' });

    const resposta = await enviar(endereco, assinatura);

    expect(resposta.status).toBe(400);
  });
});
