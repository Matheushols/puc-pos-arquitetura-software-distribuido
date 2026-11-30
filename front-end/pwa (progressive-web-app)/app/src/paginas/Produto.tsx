import { useParams } from 'react-router';
import { BlocoCompra } from '../componentes/BlocoCompra';
import { Galeria } from '../componentes/Galeria';
import { IndisponivelOffline } from '../componentes/IndisponivelOffline';
import { ListaAvaliacoes } from '../componentes/ListaAvaliacoes';
import { MensagemErro } from '../componentes/MensagemErro';
import { Trilha } from '../componentes/Trilha';
import { useRecurso } from '../hooks/useRecurso';
import { ErroCatalogo, ehSemConexao, obterProduto } from '../servicos/catalogo';
import type { Produto as ProdutoDominio } from '../tipos/dominio';
import { traduzirCategoria } from '../utilitarios/traducoes';
import estilos from './Produto.module.css';

function lerIdentificador(valor: string | undefined): number | null {
  const numero = Number(valor);
  return Number.isInteger(numero) && numero > 0 ? numero : null;
}

function FichaEsqueleto() {
  return (
    <div className={estilos.ficha} aria-busy="true" aria-label="Carregando produto">
      <div className={`esqueleto ${estilos.esqueletoImagem}`} />
      <div className={estilos.informacoes}>
        <div className={`esqueleto ${estilos.esqueletoTitulo}`} />
        <div className={`esqueleto ${estilos.esqueletoTexto}`} />
        <div className={`esqueleto ${estilos.esqueletoBloco}`} />
      </div>
    </div>
  );
}

function Ficha({ produto }: { produto: ProdutoDominio }) {
  return (
    <>
      <Trilha
        itens={[
          { rotulo: traduzirCategoria(produto.categoria), endereco: `/categoria/${produto.categoria}` },
          { rotulo: produto.titulo },
        ]}
      />
      <article className={estilos.ficha} aria-labelledby="titulo-produto">
        <div className={estilos.vitrine}>
          <Galeria imagens={produto.imagens} titulo={produto.titulo} />
          <ListaAvaliacoes media={produto.avaliacao} avaliacoes={produto.avaliacoes} />
        </div>
        <div className={estilos.informacoes}>
          <header className={estilos.cabecalho}>
            {produto.marca && <p className={estilos.marca}>{produto.marca}</p>}
            <h1 id="titulo-produto" className={estilos.titulo}>
              {produto.titulo}
            </h1>
          </header>
          {/* Descriptions come from the API in English and are shown as-is. */}
          <p lang="en" className={estilos.descricao}>
            {produto.descricao}
          </p>
          <BlocoCompra produto={produto} />
        </div>
      </article>
    </>
  );
}

export function Produto() {
  const { id: parametroId } = useParams();
  const id = lerIdentificador(parametroId);
  const produto = useRecurso(`produto-${id}`, (sinal) =>
    id ? obterProduto(id, sinal) : Promise.reject(new ErroCatalogo('nao-encontrado')),
  );

  if (produto.situacao === 'carregando') return <FichaEsqueleto />;
  if (produto.situacao === 'pronto') return <Ficha produto={produto.dados} />;

  if (ehSemConexao(produto.erro)) {
    return <IndisponivelOffline
        titulo="Produto indisponível sem conexão"
        aoReconectar={produto.tentarDeNovo}
        ehTituloDaPagina
      />;
  }

  const naoExiste = produto.erro instanceof ErroCatalogo && produto.erro.motivo === 'nao-encontrado';
  return naoExiste ? (
    <MensagemErro titulo="Produto não encontrado" descricao="Este endereço não corresponde a nenhum produto." />
  ) : (
    <MensagemErro
      titulo="Não foi possível carregar o produto"
      descricao="O catálogo não respondeu. Tente de novo em instantes."
      aoTentarDeNovo={produto.tentarDeNovo}
    />
  );
}
