import { GradeProdutos } from '../componentes/GradeProdutos';
import { IndisponivelOffline } from '../componentes/IndisponivelOffline';
import { MensagemErro } from '../componentes/MensagemErro';
import { temDescontoRelevante } from '../componentes/SeloDesconto';
import { Trilha } from '../componentes/Trilha';
import { useRecurso } from '../hooks/useRecurso';
import { ehSemConexao, listarVitrine } from '../servicos/catalogo';
import type { ResumoProduto } from '../tipos/dominio';
import estilos from './Listagem.module.css';

// Reuses the home page request, so once the home page was opened this page
// also works offline.
async function carregarOfertas(sinal: AbortSignal): Promise<ResumoProduto[]> {
  const produtos = await listarVitrine(sinal);
  return produtos
    .filter((produto) => produto.disponibilidade !== 'esgotado' && temDescontoRelevante(produto.percentualDesconto))
    .sort((a, b) => b.percentualDesconto - a.percentualDesconto);
}

export function Ofertas() {
  const ofertas = useRecurso('ofertas', carregarOfertas);

  return (
    <>
      <Trilha itens={[{ rotulo: 'Ofertas' }]} />
      <section className={estilos.conteudo} aria-labelledby="titulo-ofertas">
        <div className={estilos.cabecalho}>
          <h1 id="titulo-ofertas" className={estilos.titulo}>
            Ofertas do dia
          </h1>
          {ofertas.situacao === 'pronto' && (
            <p className={estilos.contagem}>{ofertas.dados.length} produtos com 15% ou mais de desconto</p>
          )}
        </div>
        {ofertas.situacao === 'erro' && ehSemConexao(ofertas.erro) ? (
          <IndisponivelOffline titulo="As ofertas ainda não foram guardadas" aoReconectar={ofertas.tentarDeNovo} />
        ) : ofertas.situacao === 'erro' ? (
          <MensagemErro
            titulo="Não foi possível carregar as ofertas"
            descricao="O catálogo não respondeu. Tente de novo em instantes."
            aoTentarDeNovo={ofertas.tentarDeNovo}
          />
        ) : (
          <GradeProdutos rotulo="Ofertas" produtos={ofertas.situacao === 'pronto' ? ofertas.dados : undefined} />
        )}
      </section>
    </>
  );
}
