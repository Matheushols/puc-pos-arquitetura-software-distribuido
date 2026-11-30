import { Link } from 'react-router';
import { limitarQuantidade, type AvisoItem, type ItemCarrinho } from '../carrinho/reducer';
import { useCarrinho } from '../hooks/useCarrinho';
import { formatarPreco } from '../utilitarios/formatarPreco';
import estilos from './LinhaCarrinho.module.css';

function descreverAviso(aviso: AvisoItem, precoAtualCentavos: number): string {
  switch (aviso.tipo) {
    case 'preco-alterado':
      return `O preço mudou de ${formatarPreco(aviso.precoAnteriorCentavos)} para ${formatarPreco(precoAtualCentavos)}.`;
    case 'estoque-insuficiente':
      return `Restam só ${aviso.disponivel} unidades. Reduza a quantidade para seguir.`;
    case 'sem-estoque':
      return 'Esgotou desde que foi adicionado. Remova para seguir.';
    case 'fora-de-venda':
      return 'Não está mais à venda. Remova para seguir.';
  }
}

function AvisoDoItem({ item }: { item: ItemCarrinho }) {
  const { dispensarAviso } = useCarrinho();
  if (!item.aviso) return null;
  const ehBloqueio = item.aviso.tipo !== 'preco-alterado';

  return (
    <p className={ehBloqueio ? `${estilos.aviso} ${estilos.bloqueio}` : estilos.aviso}>
      {descreverAviso(item.aviso, item.precoCentavos)}
      {!ehBloqueio && (
        <button type="button" className={estilos.entendi} onClick={() => dispensarAviso(item.id)}>
          Entendi
        </button>
      )}
    </p>
  );
}

export function LinhaCarrinho({ item }: { item: ItemCarrinho }) {
  const { alterarQuantidade, remover } = useCarrinho();
  const quantidadeMaxima = Math.max(limitarQuantidade(Number.MAX_SAFE_INTEGER, item.estoque), item.quantidade);
  const idCampo = `quantidade-${item.id}`;

  return (
    <li className={estilos.linha}>
      <img
        src={item.miniatura}
        alt=""
        crossOrigin="anonymous"
        width={80}
        height={80}
        loading="lazy"
        className={estilos.miniatura}
      />
      <div className={estilos.descricao}>
        <Link to={`/produto/${item.id}`} className={estilos.titulo}>
          {item.titulo}
        </Link>
        <p className={estilos.unitario}>
          <span className="preco">{formatarPreco(item.precoCentavos)}</span> cada
        </p>
        <AvisoDoItem item={item} />
      </div>
      <div className={estilos.controles}>
        <label htmlFor={idCampo} className="visualmente-oculto">
          Quantidade de {item.titulo}
        </label>
        <select
          id={idCampo}
          value={item.quantidade}
          onChange={(evento) => alterarQuantidade(item.id, Number(evento.target.value))}
          className={estilos.quantidade}
        >
          {Array.from({ length: quantidadeMaxima }, (_, indice) => indice + 1).map((valor) => (
            <option key={valor} value={valor}>
              {valor}
            </option>
          ))}
        </select>
        <button type="button" className={estilos.remover} onClick={() => remover(item.id)}>
          Remover<span className="visualmente-oculto"> {item.titulo}</span>
        </button>
      </div>
      <p className={`preco ${estilos.total}`}>{formatarPreco(item.precoCentavos * item.quantidade)}</p>
    </li>
  );
}
