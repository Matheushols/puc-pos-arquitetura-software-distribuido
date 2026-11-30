import { Link } from 'react-router';
import { useRolagemHorizontal } from '../hooks/useRolagemHorizontal';
import type { ResumoProduto } from '../tipos/dominio';
import { formatarPreco } from '../utilitarios/formatarPreco';
import { calcularPrecoOriginal } from '../utilitarios/montarVitrine';
import { traduzirCategoria } from '../utilitarios/traducoes';
import { SetaRolagem } from './SetaRolagem';
import estilos from './CarrosselDestaques.module.css';

interface PropriedadesSlide {
  produto: ResumoProduto;
  posicao: number;
  total: number;
}

function Slide({ produto, posicao, total }: PropriedadesSlide) {
  const categoria = traduzirCategoria(produto.categoria);
  const desconto = Math.round(produto.percentualDesconto);

  return (
    <li className={estilos.slide} aria-roledescription="slide" aria-label={`${posicao} de ${total}`}>
      <div className={estilos.texto}>
        <p className={estilos.chamada}>Oferta do dia · {categoria}</p>
        <h3 className={estilos.titulo}>{produto.titulo}</h3>
        <div className={estilos.precos}>
          <s className={estilos.original}>
            <span className="visualmente-oculto">Preço original </span>
            {formatarPreco(calcularPrecoOriginal(produto.precoCentavos, produto.percentualDesconto))}
          </s>
          <p className={estilos.linhaPreco}>
            <span className={`preco ${estilos.preco}`}>{formatarPreco(produto.precoCentavos)}</span>
            <span className={estilos.desconto}>{desconto}% OFF</span>
          </p>
          <p className={estilos.envio}>{produto.envio}</p>
        </div>
        <div className={estilos.acoes}>
          <Link to={`/produto/${produto.id}`} className={estilos.principal}>
            Ver oferta<span className="visualmente-oculto">: {produto.titulo}</span>
          </Link>
          <Link to={`/categoria/${produto.categoria}`} className={estilos.secundaria}>
            Mais em {categoria}
          </Link>
        </div>
      </div>
      <div className={estilos.moldura}>
        <img
          src={produto.miniatura}
          alt=""
          crossOrigin="anonymous"
          width={300}
          height={300}
          loading={posicao === 1 ? 'eager' : 'lazy'}
          className={estilos.imagem}
        />
      </div>
    </li>
  );
}

/*
 * No autoplay: the README allows one piece of motion in the app (the cart
 * counter), and content that moves on its own is hard to read and to use
 * with a keyboard or a screen reader. The user moves it with arrows, dots,
 * swipe or the trackpad.
 */
export function CarrosselDestaques({ produtos }: { produtos?: ResumoProduto[] }) {
  if (!produtos) {
    return <div className={`esqueleto ${estilos.esqueleto}`} aria-busy="true" aria-label="Carregando destaques" />;
  }
  return <Carrossel produtos={produtos} />;
}

// Lives apart from the skeleton so the scroll hook attaches to a track that
// already exists when its effect runs.
function Carrossel({ produtos }: { produtos: ResumoProduto[] }) {
  const { trilho, podeVoltar, podeAvancar, indiceVisivel, rolar, irPara } = useRolagemHorizontal<HTMLUListElement>();

  return (
    <section className={estilos.carrossel} aria-roledescription="carrossel" aria-label="Ofertas em destaque">
      <div className={estilos.janela}>
        <SetaRolagem direcao={-1} rotulo="Destaque anterior" desabilitada={!podeVoltar} aoClicar={() => rolar(-1)} />
        <ul ref={trilho} className={estilos.trilho}>
          {produtos.map((produto, indice) => (
            <Slide key={produto.id} produto={produto} posicao={indice + 1} total={produtos.length} />
          ))}
        </ul>
        <SetaRolagem direcao={1} rotulo="Próximo destaque" desabilitada={!podeAvancar} aoClicar={() => rolar(1)} />
      </div>
      <div className={estilos.pontos}>
        {produtos.map((produto, indice) => (
          <button
            key={produto.id}
            type="button"
            className={estilos.ponto}
            aria-label={`Ir para o destaque ${indice + 1}`}
            aria-current={indice === indiceVisivel ? 'true' : undefined}
            onClick={() => irPara(indice)}
          />
        ))}
      </div>
    </section>
  );
}
