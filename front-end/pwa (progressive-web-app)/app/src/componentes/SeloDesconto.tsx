import estilos from './SeloDesconto.module.css';

// Almost every product carries some discount. Badging all of them would turn
// the offer colour into noise, so only meaningful discounts get one.
export const LIMIAR_SELO_DESCONTO = 15;

export function temDescontoRelevante(percentual: number): boolean {
  return percentual >= LIMIAR_SELO_DESCONTO;
}

export function SeloDesconto({ percentual }: { percentual: number }) {
  if (!temDescontoRelevante(percentual)) return null;
  return <span className={estilos.selo}>-{Math.round(percentual)}%</span>;
}
