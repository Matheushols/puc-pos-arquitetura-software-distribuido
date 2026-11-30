// Prices stay in dollars: converting with a made-up rate would show false data
// on a payment screen, and Stripe must charge the same currency the store shows.
const FORMATADOR_DOLAR = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'USD',
});

export function formatarPreco(centavos: number): string {
  return FORMATADOR_DOLAR.format(centavos / 100);
}

export function converterParaCentavos(valorEmDolar: number): number {
  return Math.round(valorEmDolar * 100);
}
