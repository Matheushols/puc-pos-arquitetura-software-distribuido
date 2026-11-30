import { Link } from 'react-router';
import { GradeProdutos } from '../componentes/GradeProdutos';
import { Trilha } from '../componentes/Trilha';
import { useOnline } from '../hooks/useOnline';
import { useRecurso } from '../hooks/useRecurso';
import { listarCategoriasVisitadas, listarProdutosVisitados } from '../servicos/cacheOffline';
import estilos from './Offline.module.css';

async function carregarConteudoOffline() {
  const [categorias, produtos] = await Promise.all([listarCategoriasVisitadas(), listarProdutosVisitados()]);
  return { categorias, produtos };
}

const O_QUE_FUNCIONA = [
  'Abrir a loja e navegar pelo que já foi visitado',
  'Buscar entre os produtos já vistos, com resultado parcial',
  'Adicionar, alterar e remover itens do carrinho',
  'Ver o resumo e o total do carrinho',
];

const O_QUE_NAO_FUNCIONA = [
  'Abrir produtos e categorias nunca visitados',
  'Finalizar a compra: o pagamento precisa de conexão',
];

export function Offline() {
  const estaOnline = useOnline();
  const conteudo = useRecurso('conteudo-offline', carregarConteudoOffline);

  return (
    <>
      <Trilha itens={[{ rotulo: 'Disponível offline' }]} />
      <div className={estilos.pagina}>
        <header className={estilos.cabecalho}>
          <h1 className={estilos.titulo}>O que funciona sem conexão</h1>
          <p className={estilos.estado}>
            {estaOnline ? 'Você está conectado agora.' : 'Você está sem conexão agora.'}
          </p>
        </header>

        <div className={estilos.colunas}>
          <section aria-labelledby="titulo-funciona" className={estilos.quadro}>
            <h2 id="titulo-funciona">Funciona</h2>
            <ul>
              {O_QUE_FUNCIONA.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ul>
          </section>
          <section aria-labelledby="titulo-nao-funciona" className={estilos.quadro}>
            <h2 id="titulo-nao-funciona">Precisa de conexão</h2>
            <ul>
              {O_QUE_NAO_FUNCIONA.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ul>
          </section>
        </div>

        {conteudo.situacao === 'pronto' && conteudo.dados.categorias.length > 0 && (
          <section aria-labelledby="titulo-categorias-offline" className={estilos.secao}>
            <h2 id="titulo-categorias-offline">Categorias guardadas</h2>
            <ul className={estilos.categorias}>
              {conteudo.dados.categorias.map((categoria) => (
                <li key={categoria.slug}>
                  <Link to={`/categoria/${categoria.slug}`}>{categoria.nome}</Link>
                </li>
              ))}
            </ul>
          </section>
        )}

        <section aria-labelledby="titulo-produtos-offline" className={estilos.secao}>
          <h2 id="titulo-produtos-offline">Produtos guardados</h2>
          {conteudo.situacao === 'pronto' && conteudo.dados.produtos.length === 0 ? (
            <p className={estilos.vazio}>Nenhum produto foi aberto neste aparelho ainda.</p>
          ) : (
            <GradeProdutos
              rotulo="Produtos guardados"
              produtos={conteudo.situacao === 'pronto' ? conteudo.dados.produtos : undefined}
            />
          )}
        </section>
      </div>
    </>
  );
}
