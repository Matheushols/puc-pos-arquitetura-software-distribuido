import { useMemo } from 'react';
import { useParams, useSearchParams } from 'react-router';
import { GradeProdutos } from '../componentes/GradeProdutos';
import { IndisponivelOffline } from '../componentes/IndisponivelOffline';
import { MensagemErro } from '../componentes/MensagemErro';
import { Trilha } from '../componentes/Trilha';
import { TrilhoFiltros } from '../componentes/TrilhoFiltros';
import { useCategorias } from '../hooks/useCategorias';
import { useRecurso } from '../hooks/useRecurso';
import { ErroCatalogo, ehSemConexao, listarPorCategoria } from '../servicos/catalogo';
import type { Ordenacao } from '../tipos/dominio';
import { aplicarFiltros, calcularFaixaPreco, type FiltrosListagem } from '../utilitarios/filtrarProdutos';
import { traduzirCategoria } from '../utilitarios/traducoes';
import estilos from './Listagem.module.css';

const ORDENACOES: Ordenacao[] = ['relevancia', 'menor-preco', 'maior-preco', 'melhor-avaliacao'];

// Filters live in the URL so a filtered view survives reload, back navigation
// and the offline cache, and can be shared.
function lerFiltros(parametros: URLSearchParams): FiltrosListagem {
  const ate = Number(parametros.get('ate'));
  const ordem = parametros.get('ordem') as Ordenacao | null;
  return {
    precoMaximoCentavos: Number.isInteger(ate) && ate > 0 ? ate : null,
    somenteEmEstoque: parametros.get('estoque') === '1',
    ordenacao: ordem && ORDENACOES.includes(ordem) ? ordem : 'relevancia',
  };
}

function escreverFiltros(filtros: FiltrosListagem): URLSearchParams {
  const parametros = new URLSearchParams();
  if (filtros.precoMaximoCentavos !== null) parametros.set('ate', String(filtros.precoMaximoCentavos));
  if (filtros.somenteEmEstoque) parametros.set('estoque', '1');
  if (filtros.ordenacao !== 'relevancia') parametros.set('ordem', filtros.ordenacao);
  return parametros;
}

export function Categoria() {
  const { slug = '' } = useParams();
  const [parametros, setParametros] = useSearchParams();
  const categorias = useCategorias();
  const produtos = useRecurso(`categoria-${slug}`, (sinal) => listarPorCategoria(slug, sinal));
  const filtros = lerFiltros(parametros);
  const nome = traduzirCategoria(slug);

  const todos = produtos.situacao === 'pronto' ? produtos.dados : undefined;
  const faixa = useMemo(() => calcularFaixaPreco(todos ?? []), [todos]);
  const visiveis = todos ? aplicarFiltros(todos, filtros) : undefined;

  return (
    <>
      <Trilha itens={[{ rotulo: nome }]} />
      <div className={estilos.listagem}>
        <TrilhoFiltros
          categorias={categorias}
          filtros={
            todos
              ? { filtros, faixa, aoMudar: (novos) => setParametros(escreverFiltros(novos), { replace: true }) }
              : undefined
          }
        />
        <section className={estilos.conteudo} aria-labelledby="titulo-categoria">
          <div className={estilos.cabecalho}>
            <h1 id="titulo-categoria" className={estilos.titulo}>
              {nome}
            </h1>
            {visiveis && (
              <p className={estilos.contagem} aria-live="polite">
                {visiveis.length} de {todos?.length} produtos
              </p>
            )}
          </div>

          {produtos.situacao === 'erro' && ehSemConexao(produtos.erro) ? (
            <IndisponivelOffline titulo="Categoria indisponível sem conexão" aoReconectar={produtos.tentarDeNovo} />
          ) : produtos.situacao === 'erro' ? (
            <MensagemErro
              titulo={
                produtos.erro instanceof ErroCatalogo && produtos.erro.motivo === 'nao-encontrado'
                  ? 'Categoria não encontrada'
                  : 'Não foi possível carregar esta categoria'
              }
              descricao="Escolha outra categoria ao lado ou tente de novo."
              aoTentarDeNovo={produtos.tentarDeNovo}
            />
          ) : visiveis?.length === 0 ? (
            <p className={estilos.vazio}>Nenhum produto atende aos filtros escolhidos.</p>
          ) : (
            <GradeProdutos rotulo={`Produtos de ${nome}`} produtos={visiveis} />
          )}
        </section>
      </div>
    </>
  );
}
