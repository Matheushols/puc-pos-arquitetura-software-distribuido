import { useEffect, useState } from 'react';
import type { ItemCarrinho } from '../carrinho/reducer';
import { ErroPagamento, iniciarPagamento, type ProblemaItem } from '../servicos/pagamento';
import estilos from './BotaoPagar.module.css';

function descreverProblema(problema: ProblemaItem, itens: ItemCarrinho[]): string {
  const titulo = itens.find((item) => item.id === problema.id)?.titulo ?? `Produto ${problema.id}`;
  if (problema.motivo === 'estoque-insuficiente') return `${titulo}: restam ${problema.disponivel} unidades`;
  if (problema.motivo === 'sem-estoque') return `${titulo}: esgotado`;
  return `${titulo}: não está mais à venda`;
}

function descreverFalha(erro: unknown, itens: ItemCarrinho[]): string {
  if (!(erro instanceof ErroPagamento)) return 'Não foi possível iniciar o pagamento. Tente de novo.';
  switch (erro.motivo) {
    case 'sem-conexao':
      return 'O serviço de pagamento não respondeu. Confira a conexão e tente de novo.';
    case 'itens-indisponiveis':
      return `Ajuste o carrinho antes de pagar. ${erro.problemas.map((p) => descreverProblema(p, itens)).join('; ')}.`;
    case 'indisponivel':
      return 'O pagamento está indisponível no momento. Seu carrinho continua guardado.';
    case 'falha':
      return 'Não foi possível iniciar o pagamento. Tente de novo.';
  }
}

export function BotaoPagar({ itens }: { itens: ItemCarrinho[] }) {
  const [estaEnviando, setEstaEnviando] = useState(false);
  const [falha, setFalha] = useState<string | null>(null);

  // Coming back from Stripe with the browser's back button restores this page
  // from the back-forward cache, still showing "opening". Reset it.
  useEffect(() => {
    const restaurar = (evento: PageTransitionEvent) => {
      if (evento.persisted) setEstaEnviando(false);
    };
    window.addEventListener('pageshow', restaurar);
    return () => window.removeEventListener('pageshow', restaurar);
  }, []);

  const pagar = async () => {
    setEstaEnviando(true);
    setFalha(null);
    try {
      // Leaving the app: Stripe's hosted page collects the card, so card
      // data never touches this domain.
      window.location.assign(await iniciarPagamento(itens));
    } catch (erro) {
      setFalha(descreverFalha(erro, itens));
      setEstaEnviando(false);
    }
  };

  return (
    <div className={estilos.pagamento}>
      <button type="button" className={estilos.botao} onClick={pagar} disabled={estaEnviando}>
        {estaEnviando ? 'Abrindo pagamento…' : 'Ir para o pagamento'}
      </button>
      {falha && (
        <p className={estilos.falha} role="alert">
          {falha}
        </p>
      )}
      <p className={estilos.nota}>Pagamento seguro pelo Stripe, em modo de teste.</p>
    </div>
  );
}
