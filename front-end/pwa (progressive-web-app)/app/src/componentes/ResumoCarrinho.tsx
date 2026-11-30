import type { ReactNode } from 'react';
import { calcularSubtotalCentavos, contarUnidades, type ItemCarrinho } from '../carrinho/reducer';
import { formatarPreco } from '../utilitarios/formatarPreco';
import estilos from './ResumoCarrinho.module.css';

interface PropriedadesResumo {
  itens: ItemCarrinho[];
  children?: ReactNode;
}

export function ResumoCarrinho({ itens, children }: PropriedadesResumo) {
  const unidades = contarUnidades(itens);

  return (
    <aside className={estilos.resumo} aria-labelledby="titulo-resumo">
      <h2 id="titulo-resumo" className={estilos.titulo}>
        Resumo do pedido
      </h2>
      <dl className={estilos.linhas}>
        <div>
          <dt>
            {unidades} {unidades === 1 ? 'unidade' : 'unidades'}
          </dt>
          <dd className="preco">{formatarPreco(calcularSubtotalCentavos(itens))}</dd>
        </div>
        <div className={estilos.total}>
          <dt>Total</dt>
          <dd className="preco">{formatarPreco(calcularSubtotalCentavos(itens))}</dd>
        </div>
      </dl>
      <p className={estilos.nota}>
        Valor em dólares americanos. O total cobrado é recalculado pelo servidor com os preços atuais do catálogo.
      </p>
      {children}
    </aside>
  );
}
