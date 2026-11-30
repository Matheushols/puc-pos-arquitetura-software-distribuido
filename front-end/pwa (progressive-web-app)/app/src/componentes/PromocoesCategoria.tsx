import { Link } from 'react-router';
import type { PromocaoCategoria } from '../utilitarios/montarVitrine';
import { traduzirCategoria } from '../utilitarios/traducoes';
import estilos from './PromocoesCategoria.module.css';

export function PromocoesCategoria({ promocoes }: { promocoes: PromocaoCategoria[] }) {
  if (promocoes.length === 0) return null;

  return (
    <section aria-labelledby="titulo-promocoes" className={estilos.secao}>
      <h2 id="titulo-promocoes" className="visualmente-oculto">
        Promoções por categoria
      </h2>
      <ul className={estilos.lista}>
        {promocoes.map((promocao) => {
          const nome = traduzirCategoria(promocao.categoria);
          return (
            <li key={promocao.categoria}>
              <Link to={`/categoria/${promocao.categoria}`} className={estilos.cartao}>
                <span className={estilos.texto}>
                  <span className={estilos.rotulo}>{nome}</span>
                  <span className={estilos.chamada}>
                    Até <strong className={estilos.desconto}>{promocao.maiorDesconto}% OFF</strong>
                  </span>
                  <span className={estilos.detalhe}>
                    {promocao.quantidadeEmOferta} {promocao.quantidadeEmOferta === 1 ? 'oferta' : 'ofertas'} ·{' '}
                    <span className={estilos.ver}>Ver categoria</span>
                  </span>
                </span>
                <span className={estilos.imagens} aria-hidden="true">
                  {promocao.imagens.map((imagem) => (
                    <img key={imagem} src={imagem} alt="" crossOrigin="anonymous" loading="lazy" width={96} height={96} />
                  ))}
                </span>
              </Link>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
