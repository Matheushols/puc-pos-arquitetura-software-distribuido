import { useSearchParams } from 'react-router';
import { GradeProdutos } from '../componentes/GradeProdutos';
import { MensagemErro } from '../componentes/MensagemErro';
import { Trilha } from '../componentes/Trilha';
import { TrilhoFiltros } from '../componentes/TrilhoFiltros';
import { useCategorias } from '../hooks/useCategorias';
import { useRecurso } from '../hooks/useRecurso';
import { buscarProdutos } from '../servicos/catalogo';
import estilos from './Listagem.module.css';

export function Busca() {
  const [parametros] = useSearchParams();
  const termo = (parametros.get('q') ?? '').trim();
  const categorias = useCategorias();
  const resultado = useRecurso(`busca-${termo}`, (sinal) =>
    termo ? buscarProdutos(termo, sinal) : Promise.resolve([]),
  );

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
            {resultado.situacao === 'pronto' && termo && (
              <p className={estilos.contagem} aria-live="polite">
                {resultado.dados.length} {resultado.dados.length === 1 ? 'produto' : 'produtos'}
              </p>
            )}
          </div>

          {!termo ? (
            <p className={estilos.vazio}>Digite o que procura na barra de busca.</p>
          ) : resultado.situacao === 'erro' ? (
            <MensagemErro
              titulo="A busca não respondeu"
              descricao="Tente de novo em instantes."
              aoTentarDeNovo={resultado.tentarDeNovo}
            />
          ) : resultado.situacao === 'pronto' && resultado.dados.length === 0 ? (
            <p className={estilos.vazio}>Nenhum produto encontrado para “{termo}”.</p>
          ) : (
            <GradeProdutos
              rotulo="Resultados da busca"
              produtos={resultado.situacao === 'pronto' ? resultado.dados : undefined}
            />
          )}
        </section>
      </div>
    </>
  );
}
