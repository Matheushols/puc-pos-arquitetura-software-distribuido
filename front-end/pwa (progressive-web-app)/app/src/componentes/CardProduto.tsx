import { Link } from 'react-router';
import type { ResumoProduto } from '../tipos/dominio';
import { formatarPreco } from '../utilitarios/formatarPreco';
import { calcularPrecoOriginal } from '../utilitarios/montarVitrine';
import { ehEntregaExpressa } from '../utilitarios/traducoes';
import { temDescontoRelevante } from './SeloDesconto';
import estilos from './CardProduto.module.css';

function Detalhe({ produto }: { produto: ResumoProduto }) {
  if (produto.disponibilidade === 'esgotado') {
    return <span className={estilos.esgotado}>Esgotado</span>;
  }
  if (ehEntregaExpressa(produto.envio)) {
    return <span className={estilos.entrega}>Entrega em 24h</span>;
  }
  return (
    <span className={estilos.avaliacao}>
      <span aria-hidden="true">★</span> {produto.avaliacao.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}
      <span className="visualmente-oculto"> de 5 estrelas</span>
    </span>
  );
}

export function CardProduto({ produto }: { produto: ResumoProduto }) {
  const mostraPrecoOriginal = temDescontoRelevante(produto.percentualDesconto);

  return (
    <article className={estilos.card}>
      <Link to={`/produto/${produto.id}`} className={estilos.link}>
        <div className={estilos.moldura}>
          {/* crossOrigin keeps the CDN response readable (not opaque), so the
              service worker can check its status before caching it. */}
          <img
            src={produto.miniatura}
            alt=""
            loading="lazy"
            decoding="async"
            crossOrigin="anonymous"
            width={300}
            height={300}
            className={estilos.imagem}
          />
        </div>
        <div className={estilos.corpo}>
          <h3 className={estilos.titulo}>{produto.titulo}</h3>
          {/* Marketplace reading order: the old price small on top, then the
              price as the heaviest element with the discount beside it. */}
          <div className={estilos.precos}>
            {mostraPrecoOriginal && (
              <s className={estilos.original}>
                <span className="visualmente-oculto">Preço original </span>
                {formatarPreco(calcularPrecoOriginal(produto.precoCentavos, produto.percentualDesconto))}
              </s>
            )}
            <p className={estilos.linhaPreco}>
              <span className={`preco ${estilos.preco}`}>{formatarPreco(produto.precoCentavos)}</span>
              {mostraPrecoOriginal && (
                <span className={estilos.desconto}>{Math.round(produto.percentualDesconto)}% OFF</span>
              )}
            </p>
          </div>
          <Detalhe produto={produto} />
        </div>
      </Link>
    </article>
  );
}

export function CardProdutoEsqueleto() {
  return (
    <div className={estilos.card} aria-hidden="true">
      <div className={`${estilos.moldura} esqueleto`} />
      <div className={estilos.corpo}>
        <div className={`esqueleto ${estilos.linhaEsqueleto}`} />
        <div className={`esqueleto ${estilos.linhaEsqueleto} ${estilos.linhaCurta}`} />
      </div>
    </div>
  );
}
