import { useState } from 'react';
import { limitarQuantidade } from '../carrinho/reducer';
import { useCarrinho } from '../hooks/useCarrinho';
import type { ResumoProduto } from '../tipos/dominio';
import estilos from './BotaoAdicionar.module.css';

export function BotaoAdicionar({ produto }: { produto: ResumoProduto }) {
  const { itens, adicionar } = useCarrinho();
  const [quantidade, setQuantidade] = useState(1);
  const [confirmacao, setConfirmacao] = useState('');

  const noCarrinho = itens.find((item) => item.id === produto.id)?.quantidade ?? 0;
  const maximoAdicionavel = limitarQuantidade(Number.MAX_SAFE_INTEGER, produto.estoque) - noCarrinho;

  if (produto.disponibilidade === 'esgotado') {
    return (
      <button type="button" className={estilos.botao} disabled>
        Esgotado
      </button>
    );
  }

  const adicionarAoCarrinho = () => {
    adicionar(produto, quantidade);
    setConfirmacao(`${quantidade} ${quantidade === 1 ? 'unidade adicionada' : 'unidades adicionadas'} ao carrinho`);
    setQuantidade(1);
  };

  return (
    <div className={estilos.compra}>
      <div className={estilos.linha}>
        <label className={estilos.quantidade}>
          <span className="visualmente-oculto">Quantidade</span>
          <select
            value={quantidade}
            onChange={(evento) => setQuantidade(Number(evento.target.value))}
            disabled={maximoAdicionavel <= 0}
          >
            {Array.from({ length: Math.max(maximoAdicionavel, 1) }, (_, indice) => indice + 1).map((valor) => (
              <option key={valor} value={valor}>
                {valor}
              </option>
            ))}
          </select>
        </label>
        <button
          type="button"
          className={estilos.botao}
          onClick={adicionarAoCarrinho}
          disabled={maximoAdicionavel <= 0}
        >
          Adicionar ao carrinho
        </button>
      </div>
      <p className={estilos.aviso} aria-live="polite">
        {maximoAdicionavel <= 0 ? 'Você já tem a quantidade máxima deste item no carrinho.' : confirmacao}
      </p>
    </div>
  );
}
