import Stripe from 'stripe';

// The slice of the Stripe SDK the service uses. Routes depend on this, not on
// the SDK itself, so tests can hand in a fake without touching the network.
export type ClienteStripe = Pick<Stripe, 'checkout' | 'webhooks'>;

export function criarClienteStripe(chaveSecreta: string | null): ClienteStripe | null {
  if (!chaveSecreta) return null;
  if (!chaveSecreta.startsWith('sk_test_')) {
    // The project runs in test mode only. Refusing a live key keeps a real
    // charge from ever happening by mistake.
    throw new Error('STRIPE_SECRET_KEY precisa ser uma chave de teste (sk_test_)');
  }
  return new Stripe(chaveSecreta);
}
