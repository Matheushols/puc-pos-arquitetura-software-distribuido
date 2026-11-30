import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import type { ItemCarrinho } from '../carrinho/reducer';
import { MensagemErro } from '../componentes/MensagemErro';
import { ResumoCarrinho } from '../componentes/ResumoCarrinho';
import { useCarrinho } from '../hooks/useCarrinho';
import { useRecurso } from '../hooks/useRecurso';
import { consultarSessao } from '../servicos/pagamento';
import { formatarPreco } from '../utilitarios/formatarPreco';
import estilos from './Retorno.module.css';

/*
 * Landing here is not proof of payment: anyone can type this URL. The page
 * asks the service whether the Stripe session is complete before clearing
 * the cart. The paid order itself is recorded by the webhook.
 */
export function Sucesso() {
  const [parametros] = useSearchParams();
  const idSessao = parametros.get('sessao') ?? '';
  const { itens, estaCarregado, limpar } = useCarrinho();
  const sessao = useRecurso(`sessao-${idSessao}`, (sinal) =>
    idSessao ? consultarSessao(idSessao, sinal) : Promise.reject(new Error('Sem sessão')),
  );
  const [itensComprados, setItensComprados] = useState<ItemCarrinho[] | null>(null);

  const estaPago = sessao.situacao === 'pronto' && sessao.dados.situacao === 'complete';

  // Keeps a copy of what was bought for the summary, then empties the cart.
  if (estaPago && estaCarregado && itensComprados === null) setItensComprados(itens);

  useEffect(() => {
    if (itensComprados !== null) limpar();
  }, [itensComprados, limpar]);

  if (sessao.situacao === 'carregando') {
    return <div className={`esqueleto ${estilos.esqueleto}`} aria-busy="true" aria-label="Confirmando pagamento" />;
  }

  if (sessao.situacao === 'erro') {
    return (
      <MensagemErro
        titulo="Não foi possível confirmar o pagamento"
        descricao="Não encontramos um pagamento para este endereço. Se você acabou de pagar, o recibo do Stripe chega por e-mail; seu carrinho não foi alterado."
      />
    );
  }

  if (!estaPago) {
    return (
      <MensagemErro
        titulo="Pagamento ainda não confirmado"
        descricao="O Stripe ainda não concluiu esta sessão. Seu carrinho foi mantido."
      />
    );
  }

  return (
    <section className={estilos.retorno} aria-labelledby="titulo-sucesso">
      <div className={estilos.cabecalho}>
        <p className={estilos.confirmado}>Pagamento confirmado</p>
        <h1 id="titulo-sucesso" className={estilos.titulo}>
          Obrigado pela compra
        </h1>
        {sessao.dados.totalCentavos !== null && (
          <p className={estilos.texto}>
            Total cobrado pelo Stripe:{' '}
            <span className="preco">{formatarPreco(sessao.dados.totalCentavos)}</span>
          </p>
        )}
        <p className={estilos.texto}>Ambiente de teste: nenhuma cobrança real foi feita.</p>
      </div>
      {itensComprados && itensComprados.length > 0 && <ResumoCarrinho itens={itensComprados} />}
      <Link to="/" className={estilos.acao}>
        Continuar comprando
      </Link>
    </section>
  );
}
