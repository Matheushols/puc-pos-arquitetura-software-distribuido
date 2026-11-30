import { Link } from 'react-router';
import { useRolagemHorizontal } from '../hooks/useRolagemHorizontal';
import type { ResumoProduto } from '../tipos/dominio';
import { CardProduto, CardProdutoEsqueleto } from './CardProduto';
import { SetaRolagem } from './SetaRolagem';
import estilos from './Prateleira.module.css';

const QUANTIDADE_ESQUELETOS = 6;

interface PropriedadesPrateleira {
  id: string;
  titulo: string;
  descricao?: string;
  produtos?: ResumoProduto[];
  enderecoVerTodos?: string;
}

export function Prateleira({ id, titulo, descricao, produtos, enderecoVerTodos }: PropriedadesPrateleira) {
  const { trilho, podeVoltar, podeAvancar, rolar } = useRolagemHorizontal<HTMLUListElement>();
  const idTitulo = `titulo-${id}`;

  if (produtos?.length === 0) return null;

  return (
    <section className={estilos.prateleira} aria-labelledby={idTitulo}>
      <header className={estilos.cabecalho}>
        <div>
          <h2 id={idTitulo} className={estilos.titulo}>
            {titulo}
          </h2>
          {descricao && <p className={estilos.descricao}>{descricao}</p>}
        </div>
        {enderecoVerTodos && (
          <Link to={enderecoVerTodos} className={estilos.verTodos}>
            Ver todos<span className="visualmente-oculto"> de {titulo}</span>
          </Link>
        )}
      </header>
      <div className={estilos.janela}>
        <SetaRolagem direcao={-1} rotulo={`Voltar em ${titulo}`} desabilitada={!podeVoltar} aoClicar={() => rolar(-1)} />
        <ul ref={trilho} className={estilos.trilho} aria-busy={!produtos}>
          {produtos
            ? produtos.map((produto) => (
                <li key={produto.id} className={estilos.item}>
                  <CardProduto produto={produto} />
                </li>
              ))
            : Array.from({ length: QUANTIDADE_ESQUELETOS }, (_, indice) => (
                <li key={indice} className={estilos.item}>
                  <CardProdutoEsqueleto />
                </li>
              ))}
        </ul>
        <SetaRolagem direcao={1} rotulo={`Avançar em ${titulo}`} desabilitada={!podeAvancar} aoClicar={() => rolar(1)} />
      </div>
    </section>
  );
}
