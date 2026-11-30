import { useSearchParams } from 'react-router';
import { GradeProdutos } from '../componentes/GradeProdutos';
import { MensagemErro } from '../componentes/MensagemErro';
import { Trilha } from '../componentes/Trilha';
import { TrilhoFiltros } from '../componentes/TrilhoFiltros';
import { useCategorias } from '../hooks/useCategorias';
import { useRecurso } from '../hooks/useRecurso';
import { buscarNoCache } from '../servicos/cacheOffline';
import { buscarProdutos, ehSemConexao } from '../servicos/catalogo';
import type { ResumoProduto } from '../tipos/dominio';
import estilos from './Listagem.module.css';

interface ResultadoBusca {
  produtos: ResumoProduto[];
  ehParcial: boolean;
}

// Offline, a search that was never made falls back to everything already in
// the cache. The result is honest about being partial.
async function buscar(termo: string, sinal: AbortSignal): Promise<ResultadoBusca> {
  if (!termo) return { produtos: [], ehParcial: false };
  try {
    return { produtos: await buscarProdutos(termo, sinal), ehParcial: false };
  } catch (erro) {
    if (!ehSemConexao(erro)) throw erro;
    return { produtos: await buscarNoCache(termo), ehParcial: true };
  }
}

export function Busca() {
  const [parametros] = useSearchParams();
  const termo = (parametros.get('q') ?? '').trim();
  const categorias = useCategorias();
  const resultado = useRecurso(`busca-${termo}`, (sinal) => buscar(termo, sinal));
  const dados = resultado.situacao === 'pronto' ? resultado.dados : undefined;

  return (
    <>
      <Trilha itens={[{ rotulo: 'Busca' }]} />
      <div className={estilos.listagem}>
        <TrilhoFiltros categorias={categorias} />
        <section className={estilos.conteudo} aria-labelledby="titulo-busca">
          <div className={estilos.cabecalho}>
            <h1 id="titulo-busca" className={estilos.titulo}>
              {termo ? `Resultados para “${termo}”` : 'Busca'}
            </h1>
            {dados && termo && (
              <p className={estilos.contagem} aria-live="polite">
                {dados.produtos.length} {dados.produtos.length === 1 ? 'produto' : 'produtos'}
              </p>
            )}
          </div>

          {dados?.ehParcial && (
            <p className={estilos.aviso} role="status">
              Resultado parcial: sem conexão, a busca considerou apenas os produtos já vistos neste aparelho.
            </p>
          )}

          {!termo ? (
            <p className={estilos.vazio}>Digite o que procura na barra de busca.</p>
          ) : resultado.situacao === 'erro' ? (
            <MensagemErro
              titulo="A busca não respondeu"
              descricao="Tente de novo em instantes."
              aoTentarDeNovo={resultado.tentarDeNovo}
            />
          ) : dados?.produtos.length === 0 ? (
            <p className={estilos.vazio}>Nenhum produto encontrado para “{termo}”.</p>
          ) : (
            <GradeProdutos rotulo="Resultados da busca" produtos={dados?.produtos} />
          )}
        </section>
      </div>
    </>
  );
}
