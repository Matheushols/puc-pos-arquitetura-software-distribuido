import { Link } from 'react-router';
import { BotaoPagar } from '../componentes/BotaoPagar';
import { LinhaCarrinho } from '../componentes/LinhaCarrinho';
import { ResumoCarrinho } from '../componentes/ResumoCarrinho';
import { Trilha } from '../componentes/Trilha';
import { useCarrinho } from '../hooks/useCarrinho';
import estilos from './Carrinho.module.css';

function CarrinhoVazio() {
  return (
    <section className={estilos.vazio}>
      <h1 className={estilos.titulo}>Seu carrinho está vazio</h1>
      <p>Os itens que você adicionar ficam guardados neste aparelho, mesmo sem conexão.</p>
      <Link to="/" className={estilos.voltar}>
        Ver produtos
      </Link>
    </section>
  );
}

export function Carrinho() {
  const { itens, estaCarregado } = useCarrinho();

  if (!estaCarregado) {
    return <div className={`esqueleto ${estilos.esqueleto}`} aria-busy="true" aria-label="Carregando carrinho" />;
  }

  return (
    <>
      <Trilha itens={[{ rotulo: 'Carrinho' }]} />
      {itens.length === 0 ? (
        <CarrinhoVazio />
      ) : (
        <div className={estilos.carrinho}>
          <section aria-labelledby="titulo-carrinho" className={estilos.itens}>
            <h1 id="titulo-carrinho" className={estilos.titulo}>
              Carrinho
            </h1>
            <ul className={estilos.lista}>
              {itens.map((item) => (
                <LinhaCarrinho key={item.id} item={item} />
              ))}
            </ul>
          </section>
          <ResumoCarrinho itens={itens}>
            <BotaoPagar itens={itens} />
          </ResumoCarrinho>
        </div>
      )}
    </>
  );
}
