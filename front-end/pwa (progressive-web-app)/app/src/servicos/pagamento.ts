import type { ItemCarrinho } from '../carrinho/reducer';

// Empty by default: /api is served from the same origin, through the Vite
// proxy locally or a reverse proxy in production.
const ENDERECO_SERVICO = import.meta.env.VITE_API_URL ?? '';

export type MotivoFalhaPagamento = 'sem-conexao' | 'itens-indisponiveis' | 'indisponivel' | 'falha';

export interface ProblemaItem {
  id: number;
  motivo: 'inexistente' | 'sem-estoque' | 'estoque-insuficiente';
  disponivel?: number;
}

export class ErroPagamento extends Error {
  readonly motivo: MotivoFalhaPagamento;
  readonly problemas: ProblemaItem[];

  constructor(motivo: MotivoFalhaPagamento, problemas: ProblemaItem[] = []) {
    super(`Falha ao iniciar pagamento: ${motivo}`);
    this.motivo = motivo;
    this.problemas = problemas;
  }
}

export interface SituacaoSessao {
  situacao: 'open' | 'complete' | 'expired';
  pagamento: 'paid' | 'unpaid' | 'no_payment_required';
  totalCentavos: number | null;
}

async function chamarServico(caminho: string, opcoes?: RequestInit): Promise<Response> {
  try {
    return await fetch(`${ENDERECO_SERVICO}${caminho}`, opcoes);
  } catch {
    throw new ErroPagamento('sem-conexao');
  }
}

/*
 * Sends only id and quantity. The price kept in the cart is for display;
 * the service looks every product up again and computes the total itself.
 */
export async function iniciarPagamento(itens: ItemCarrinho[]): Promise<string> {
  const resposta = await chamarServico('/api/checkout', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ itens: itens.map(({ id, quantidade }) => ({ id, quantidade })) }),
  });

  if (resposta.status === 409) {
    const corpo = (await resposta.json()) as { problemas: ProblemaItem[] };
    throw new ErroPagamento('itens-indisponiveis', corpo.problemas);
  }
  if (resposta.status === 503 || resposta.status === 502) throw new ErroPagamento('indisponivel');
  if (!resposta.ok) throw new ErroPagamento('falha');

  const { url } = (await resposta.json()) as { url: string };
  return url;
}

export async function consultarSessao(id: string, sinal?: AbortSignal): Promise<SituacaoSessao> {
  const resposta = await chamarServico(`/api/checkout/sessao/${encodeURIComponent(id)}`, { signal: sinal });
  if (!resposta.ok) throw new ErroPagamento(resposta.status === 503 ? 'indisponivel' : 'falha');
  return (await resposta.json()) as SituacaoSessao;
}
