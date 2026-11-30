import { Link } from 'react-router';
import { useRolagemHorizontal } from '../hooks/useRolagemHorizontal';
import type { Categoria } from '../tipos/dominio';
import { SetaRolagem } from './SetaRolagem';
import estilos from './AtalhosCategorias.module.css';

interface PropriedadesAtalhos {
  categorias: Categoria[];
  imagens: Map<string, string>;
}

export function AtalhosCategorias({ categorias, imagens }: PropriedadesAtalhos) {
  const { trilho, podeVoltar, podeAvancar, rolar } = useRolagemHorizontal<HTMLUListElement>();

  return (
    <section className={estilos.atalhos} aria-labelledby="titulo-atalhos">
      <h2 id="titulo-atalhos" className={estilos.titulo}>
        Navegue por categoria
      </h2>
      <div className={estilos.janela}>
        <SetaRolagem direcao={-1} rotulo="Categorias anteriores" desabilitada={!podeVoltar} aoClicar={() => rolar(-1)} />
        <ul ref={trilho} className={estilos.trilho}>
          {categorias.map((categoria) => (
            <li key={categoria.slug}>
              <Link to={`/categoria/${categoria.slug}`} className={estilos.atalho}>
                <span className={estilos.moldura}>
                  {imagens.get(categoria.slug) && (
                    <img
                      src={imagens.get(categoria.slug)}
                      alt=""
                      crossOrigin="anonymous"
                      loading="lazy"
                      width={72}
                      height={72}
                    />
                  )}
                </span>
                <span className={estilos.nome}>{categoria.nome}</span>
              </Link>
            </li>
          ))}
        </ul>
        <SetaRolagem direcao={1} rotulo="Mais categorias" desabilitada={!podeAvancar} aoClicar={() => rolar(1)} />
      </div>
    </section>
  );
}
