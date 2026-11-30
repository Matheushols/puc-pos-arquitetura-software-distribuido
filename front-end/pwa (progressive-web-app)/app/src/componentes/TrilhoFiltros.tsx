import type { Categoria, Ordenacao } from '../tipos/dominio';
import type { FaixaPreco, FiltrosListagem } from '../utilitarios/filtrarProdutos';
import { formatarPreco } from '../utilitarios/formatarPreco';
import { ListaCategorias } from './ListaCategorias';
import estilos from './TrilhoFiltros.module.css';

const PASSO_PRECO_CENTAVOS = 100;

const ROTULOS_ORDENACAO: Record<Ordenacao, string> = {
  relevancia: 'Relevância',
  'menor-preco': 'Menor preço',
  'maior-preco': 'Maior preço',
  'melhor-avaliacao': 'Melhor avaliação',
};

interface PropriedadesFiltros {
  filtros: FiltrosListagem;
  faixa: FaixaPreco;
  aoMudar: (filtros: FiltrosListagem) => void;
}

function arredondarParaCima(centavos: number): number {
  return Math.ceil(centavos / PASSO_PRECO_CENTAVOS) * PASSO_PRECO_CENTAVOS;
}

function FiltrosDaListagem({ filtros, faixa, aoMudar }: PropriedadesFiltros) {
  const teto = arredondarParaCima(faixa.maximoCentavos);
  const piso = Math.floor(faixa.minimoCentavos / PASSO_PRECO_CENTAVOS) * PASSO_PRECO_CENTAVOS;
  const precoAtual = filtros.precoMaximoCentavos ?? teto;

  return (
    <div className={estilos.filtros}>
      <label className={estilos.campo}>
        <span className={estilos.rotulo}>Ordenar por</span>
        <select
          value={filtros.ordenacao}
          onChange={(evento) => aoMudar({ ...filtros, ordenacao: evento.target.value as Ordenacao })}
          className={estilos.selecao}
        >
          {Object.entries(ROTULOS_ORDENACAO).map(([valor, rotulo]) => (
            <option key={valor} value={valor}>
              {rotulo}
            </option>
          ))}
        </select>
      </label>

      <label className={estilos.campo}>
        <span className={estilos.rotulo}>
          Preço até <span className="preco">{formatarPreco(precoAtual)}</span>
        </span>
        <input
          type="range"
          min={piso}
          max={teto}
          step={PASSO_PRECO_CENTAVOS}
          value={precoAtual}
          aria-valuetext={formatarPreco(precoAtual)}
          onChange={(evento) => {
            const valor = Number(evento.target.value);
            aoMudar({ ...filtros, precoMaximoCentavos: valor >= teto ? null : valor });
          }}
          className={estilos.faixa}
        />
      </label>

      <label className={estilos.opcao}>
        <input
          type="checkbox"
          checked={filtros.somenteEmEstoque}
          onChange={(evento) => aoMudar({ ...filtros, somenteEmEstoque: evento.target.checked })}
        />
        Somente em estoque
      </label>
    </div>
  );
}

interface PropriedadesTrilho {
  categorias?: Categoria[];
  filtros?: PropriedadesFiltros;
}

export function TrilhoFiltros({ categorias, filtros }: PropriedadesTrilho) {
  return (
    <aside className={estilos.trilho} aria-label="Navegação e filtros">
      <ListaCategorias categorias={categorias} />
      {filtros && <FiltrosDaListagem {...filtros} />}
    </aside>
  );
}
