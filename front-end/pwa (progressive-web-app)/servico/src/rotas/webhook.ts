import { Router, raw } from 'express';
import type Stripe from 'stripe';
import type { ClienteStripe } from '../stripe.js';

export interface DependenciasWebhook {
  stripe: ClienteStripe | null;
  segredoWebhook: string | null;
}

function registrarPedidoPago(sessao: Stripe.Checkout.Session) {
  // No database is in scope: the log is the order record. This is the one
  // place that may say an order was paid, because only here the event is
  // known to come from Stripe.
  console.info(
    `Pedido pago: sessão ${sessao.id}, total ${sessao.amount_total} centavos, itens ${sessao.metadata?.itens ?? '-'}`,
  );
}

function tratarEvento(evento: Stripe.Event) {
  switch (evento.type) {
    case 'checkout.session.completed':
      if (evento.data.object.payment_status === 'paid') registrarPedidoPago(evento.data.object);
      else console.info(`Sessão ${evento.data.object.id} concluída, pagamento pendente`);
      return;
    case 'checkout.session.async_payment_succeeded':
      registrarPedidoPago(evento.data.object);
      return;
    case 'checkout.session.async_payment_failed':
    case 'checkout.session.expired':
      console.info(`Sessão ${evento.data.object.id} sem pagamento: ${evento.type}`);
      return;
    default:
      return;
  }
}

export function criarRotaWebhook({ stripe, segredoWebhook }: DependenciasWebhook) {
  const rota = Router();

  // The signature covers the exact bytes Stripe sent, so the body must stay
  // raw: parsing it as JSON first would make every signature fail.
  rota.post('/', raw({ type: 'application/json', limit: '1mb' }), (pedido, resposta) => {
    if (!stripe || !segredoWebhook) {
      resposta.status(503).json({ erro: 'Webhook não configurado' });
      return;
    }

    const assinatura = pedido.header('stripe-signature');
    if (!assinatura || !Buffer.isBuffer(pedido.body)) {
      resposta.status(400).json({ erro: 'Assinatura ausente' });
      return;
    }

    let evento: Stripe.Event;
    try {
      evento = stripe.webhooks.constructEvent(pedido.body, assinatura, segredoWebhook);
    } catch {
      // Without a valid signature anyone could forge "payment completed".
      console.warn('Webhook recusado: assinatura inválida');
      resposta.status(400).json({ erro: 'Assinatura inválida' });
      return;
    }

    console.info(`Webhook ${evento.type} com assinatura verificada`);
    tratarEvento(evento);
    resposta.json({ recebido: true });
  });

  return rota;
}
