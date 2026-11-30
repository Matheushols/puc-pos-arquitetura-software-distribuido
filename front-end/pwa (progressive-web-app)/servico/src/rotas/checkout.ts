import { Router, json, type Response } from 'express';
import {
  ErroCatalogoIndisponivel,
  ErroCobranca,
  montarCobranca,
  type BuscarProduto,
  type Cobranca,
} from '../catalogo.js';
import type { ClienteStripe } from '../stripe.js';
import { PADRAO_ID_SESSAO, agruparItens, ehQuantidadeDentroDoLimite, esquemaPedido } from '../validacao.js';

export interface DependenciasCheckout {
  stripe: ClienteStripe | null;
  enderecoApp: string;
  buscarProduto: BuscarProduto;
}

function paraLinhasStripe(cobranca: Cobranca) {
  return cobranca.linhas.map((linha) => ({
    quantity: linha.quantidade,
    price_data: {
      currency: 'usd',
      unit_amount: linha.produto.precoCentavos,
      product_data: {
        name: linha.produto.titulo,
        images: [linha.produto.miniatura],
        metadata: { produtoId: String(linha.produto.id) },
      },
    },
  }));
}

function responderPagamentoIndisponivel(resposta: Response) {
  resposta.status(503).json({ erro: 'Pagamento não configurado neste servidor' });
}

export function criarRotaCheckout({ stripe, enderecoApp, buscarProduto }: DependenciasCheckout) {
  const rota = Router();

  rota.post('/', json({ limit: '10kb' }), async (pedido, resposta) => {
    const leitura = esquemaPedido.safeParse(pedido.body);
    if (!leitura.success) {
      resposta.status(400).json({ erro: 'Pedido inválido', detalhes: leitura.error.issues });
      return;
    }

    const itens = agruparItens(leitura.data.itens);
    if (!ehQuantidadeDentroDoLimite(itens)) {
      resposta.status(400).json({ erro: 'Quantidade acima do limite por item' });
      return;
    }
    if (!stripe) {
      responderPagamentoIndisponivel(resposta);
      return;
    }

    let cobranca: Cobranca;
    try {
      cobranca = await montarCobranca(itens, buscarProduto);
    } catch (erro) {
      if (erro instanceof ErroCobranca) {
        resposta.status(409).json({ erro: 'Itens indisponíveis', problemas: erro.problemas });
        return;
      }
      if (erro instanceof ErroCatalogoIndisponivel) {
        resposta.status(502).json({ erro: 'Catálogo indisponível para conferir os preços' });
        return;
      }
      throw erro;
    }

    const sessao = await stripe.checkout.sessions.create({
      mode: 'payment',
      line_items: paraLinhasStripe(cobranca),
      success_url: `${enderecoApp}/checkout/sucesso?sessao={CHECKOUT_SESSION_ID}`,
      cancel_url: `${enderecoApp}/checkout/cancelado`,
      metadata: { itens: itens.map((item) => `${item.id}x${item.quantidade}`).join(',') },
    });

    console.info(`Sessão ${sessao.id} criada com total recalculado de ${cobranca.totalCentavos} centavos`);
    resposta.status(201).json({ url: sessao.url });
  });

  // Lets the success page tell a paid session from a typed-in URL. The
  // authoritative record of payment is still the webhook.
  rota.get('/sessao/:id', async (pedido, resposta) => {
    const { id } = pedido.params;
    if (!PADRAO_ID_SESSAO.test(id)) {
      resposta.status(400).json({ erro: 'Sessão inválida' });
      return;
    }
    if (!stripe) {
      responderPagamentoIndisponivel(resposta);
      return;
    }

    const sessao = await stripe.checkout.sessions.retrieve(id).catch(() => null);
    if (!sessao) {
      resposta.status(404).json({ erro: 'Sessão não encontrada' });
      return;
    }

    resposta.json({
      situacao: sessao.status,
      pagamento: sessao.payment_status,
      totalCentavos: sessao.amount_total,
    });
  });

  return rota;
}
