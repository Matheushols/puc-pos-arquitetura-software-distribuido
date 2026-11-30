import type { AddressInfo } from 'node:net';
import type { Server } from 'node:http';
import { afterEach, describe, expect, it } from 'vitest';
import { criarAplicacao } from './aplicacao.js';
import type { BuscarProduto, ProdutoCobravel } from './catalogo.js';
import type { ClienteStripe } from './stripe.js';

const CATALOGO: Record<number, ProdutoCobravel> = {
  78: { id: 78, titulo: 'Notebook', precoCentavos: 199_999, estoque: 5, miniatura: 'https://exemplo/78.webp' },
  1: { id: 1, titulo: 'Máscara de cílios', precoCentavos: 999, estoque: 2, miniatura: 'https://exemplo/1.webp' },
};

const buscarProdutoFalso: BuscarProduto = async (id) => CATALOGO[id] ?? null;

function criarStripeFalso() {
  const sessoesCriadas: Record<string, unknown>[] = [];
  const stripe = {
    checkout: {
      sessions: {
        create: async (parametros: Record<string, unknown>) => {
          sessoesCriadas.push(parametros);
          return { id: 'cs_test_falso', url: 'https://checkout.stripe.com/c/pay/cs_test_falso' };
        },
      },
    },
  } as unknown as ClienteStripe;
  return { stripe, sessoesCriadas };
}

let servidor: Server | null = null;

async function subir(stripe: ClienteStripe | null) {
  const aplicacao = criarAplicacao({
    stripe,
    segredoWebhook: null,
    enderecoApp: 'http://localhost:4173',
    buscarProduto: buscarProdutoFalso,
  });
  servidor = await new Promise<Server>((resolver) => {
    const novo = aplicacao.listen(0, () => resolver(novo));
  });
  return `http://localhost:${(servidor.address() as AddressInfo).port}`;
}

function enviarPedido(endereco: string, corpo: unknown) {
  return fetch(`${endereco}/api/checkout`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(corpo),
  });
}

afterEach(() => {
  servidor?.close();
  servidor = null;
});

describe('POST /api/checkout', () => {
  it('ignora o preco enviado pelo cliente e cobra o preco do catalogo', async () => {
    const { stripe, sessoesCriadas } = criarStripeFalso();
    const endereco = await subir(stripe);

    const resposta = await enviarPedido(endereco, {
      itens: [{ id: 78, quantidade: 1, preco: 0.01, precoCentavos: 1 }],
    });

    expect(resposta.status).toBe(201);
    const linhas = sessoesCriadas[0]?.line_items as { price_data: { unit_amount: number } }[];
    expect(linhas[0]?.price_data.unit_amount).toBe(199_999);
  });

  it('soma linhas repetidas antes de checar o limite por item', async () => {
    const { stripe } = criarStripeFalso();
    const endereco = await subir(stripe);

    const resposta = await enviarPedido(endereco, {
      itens: [
        { id: 78, quantidade: 6 },
        { id: 78, quantidade: 6 },
      ],
    });

    expect(resposta.status).toBe(400);
  });

  it('recusa quantidade fracionada, negativa ou identificador nao numerico', async () => {
    const { stripe } = criarStripeFalso();
    const endereco = await subir(stripe);

    for (const item of [
      { id: 78, quantidade: 1.5 },
      { id: 78, quantidade: -1 },
      { id: '78', quantidade: 1 },
    ]) {
      const resposta = await enviarPedido(endereco, { itens: [item] });
      expect(resposta.status).toBe(400);
    }
  });

  it('aponta itens sem estoque suficiente', async () => {
    const { stripe } = criarStripeFalso();
    const endereco = await subir(stripe);

    const resposta = await enviarPedido(endereco, { itens: [{ id: 1, quantidade: 3 }] });

    expect(resposta.status).toBe(409);
    expect(await resposta.json()).toMatchObject({
      problemas: [{ id: 1, motivo: 'estoque-insuficiente', disponivel: 2 }],
    });
  });

  it('responde 503 quando a chave do Stripe nao foi configurada', async () => {
    const endereco = await subir(null);
    const resposta = await enviarPedido(endereco, { itens: [{ id: 78, quantidade: 1 }] });
    expect(resposta.status).toBe(503);
  });
});
