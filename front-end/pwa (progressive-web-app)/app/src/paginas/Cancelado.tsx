import { Link } from 'react-router';
import { contarUnidades } from '../carrinho/reducer';
import { useCarrinho } from '../hooks/useCarrinho';
import estilos from './Retorno.module.css';

// Stripe sends the user here both when they give up and when they leave
// after a declined card. Either way nothing was charged and the cart stays.
export function Cancelado() {
  const { itens } = useCarrinho();
  const unidades = contarUnidades(itens);

  return (
    <section className={estilos.retorno} aria-labelledby="titulo-cancelado">
      <div className={estilos.cabecalho}>
        <h1 id="titulo-cancelado" className={estilos.titulo}>
          Pagamento não concluído
        </h1>
        <p className={estilos.texto}>
          O pagamento foi cancelado ou o cartão foi recusado. Nenhum valor foi cobrado.
        </p>
        <p className={estilos.texto}>
          {unidades > 0
            ? `Seu carrinho continua com ${unidades} ${unidades === 1 ? 'unidade' : 'unidades'}, do jeito que estava.`
            : 'Seu carrinho está vazio.'}
        </p>
      </div>
      <Link to="/carrinho" className={estilos.acao}>
        Voltar ao carrinho
      </Link>
    </section>
  );
}
