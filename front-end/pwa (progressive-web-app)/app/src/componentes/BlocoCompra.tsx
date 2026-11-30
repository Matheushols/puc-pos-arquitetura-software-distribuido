import type { Produto } from '../tipos/dominio';
import { formatarPreco } from '../utilitarios/formatarPreco';
import { ehEntregaExpressa } from '../utilitarios/traducoes';
import { BotaoAdicionar } from './BotaoAdicionar';
import { SeloDesconto } from './SeloDesconto';
import estilos from './BlocoCompra.module.css';

const TEXTOS_DISPONIBILIDADE = {
  'em-estoque': 'Em estoque',
  'estoque-baixo': 'Últimas unidades',
  esgotado: 'Esgotado',
} as const;

export function BlocoCompra({ produto }: { produto: Produto }) {
  const temEstoque = produto.disponibilidade !== 'esgotado';

  return (
    <aside className={estilos.bloco} aria-label="Compra">
      <div className={estilos.linhaPreco}>
        <p className={`preco ${estilos.preco}`}>{formatarPreco(produto.precoCentavos)}</p>
        <SeloDesconto percentual={produto.percentualDesconto} />
      </div>

      <dl className={estilos.detalhes}>
        <div>
          <dt>Disponibilidade</dt>
          <dd className={temEstoque ? estilos.disponivel : estilos.indisponivel}>
            {TEXTOS_DISPONIBILIDADE[produto.disponibilidade]}
            {temEstoque && ` · ${produto.estoque} unidades`}
          </dd>
        </div>
        <div>
          <dt>Entrega</dt>
          <dd className={ehEntregaExpressa(produto.envio) ? estilos.disponivel : undefined}>{produto.envio}</dd>
        </div>
        <div>
          <dt>Garantia</dt>
          <dd>{produto.garantia}</dd>
        </div>
      </dl>

      <BotaoAdicionar produto={produto} />
    </aside>
  );
}
