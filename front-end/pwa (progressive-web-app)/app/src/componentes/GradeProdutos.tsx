import type { ResumoProduto } from '../tipos/dominio';
import { CardProduto, CardProdutoEsqueleto } from './CardProduto';
import estilos from './GradeProdutos.module.css';

const QUANTIDADE_ESQUELETOS = 8;

interface PropriedadesGrade {
  produtos?: ResumoProduto[];
  rotulo: string;
}

// Without products the grid draws skeletons: the layout stays put while data
// arrives, instead of a centred spinner that jumps once content lands.
export function GradeProdutos({ produtos, rotulo }: PropriedadesGrade) {
  if (!produtos) {
    return (
      <div className={estilos.grade} aria-busy="true" aria-label={`${rotulo}: carregando`}>
        {Array.from({ length: QUANTIDADE_ESQUELETOS }, (_, indice) => (
          <CardProdutoEsqueleto key={indice} />
        ))}
      </div>
    );
  }

  return (
    <ul className={estilos.grade} aria-label={rotulo}>
      {produtos.map((produto) => (
        <li key={produto.id} className={estilos.item}>
          <CardProduto produto={produto} />
        </li>
      ))}
    </ul>
  );
}
