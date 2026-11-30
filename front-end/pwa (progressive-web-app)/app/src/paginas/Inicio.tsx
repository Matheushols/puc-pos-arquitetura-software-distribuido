import { useMemo } from 'react';
import { useSearchParams } from 'react-router';
import { CarrosselDestaques } from '../componentes/CarrosselDestaques';
import { GradeProdutos } from '../componentes/GradeProdutos';
import { IndisponivelOffline } from '../componentes/IndisponivelOffline';
import { MensagemErro } from '../componentes/MensagemErro';
import { Paginacao } from '../componentes/Paginacao';
import { Prateleira } from '../componentes/Prateleira';
import { useRecurso } from '../hooks/useRecurso';
import { ehSemConexao, listarProdutos, listarVitrine } from '../servicos/catalogo';
import type { ResumoProduto } from '../tipos/dominio';
import {
  selecionarDaCategoria,
  selecionarDestaques,
  selecionarEntregaExpressa,
  selecionarMaisBemAvaliados,
  selecionarOfertas,
} from '../utilitarios/montarVitrine';
import estilos from './Inicio.module.css';

function lerPagina(valor: string | null): number {
  const numero = Number(valor);
  return Number.isInteger(numero) && numero > 0 ? numero : 1;
}

function montarVitrine(produtos: ResumoProduto[]) {
  const destaques = selecionarDestaques(produtos);
  return {
    destaques,
    ofertas: selecionarOfertas(produtos, destaques),
    expressa: selecionarEntregaExpressa(produtos),
    avaliados: selecionarMaisBemAvaliados(produtos),
    smartphones: selecionarDaCategoria(produtos, 'smartphones'),
    notebooks: selecionarDaCategoria(produtos, 'laptops'),
  };
}

function TodosOsProdutos() {
  const [parametros] = useSearchParams();
  const pagina = lerPagina(parametros.get('pagina'));
  const lista = useRecurso(`todos-${pagina}`, (sinal) => listarProdutos({ pagina, ordenacao: 'relevancia' }, sinal));

  return (
    <section aria-labelledby="titulo-todos" className={estilos.todos}>
      <div className={estilos.cabecalhoSecao}>
        <h2 id="titulo-todos" className={estilos.tituloSecao}>
          Todos os produtos
        </h2>
        {lista.situacao === 'pronto' && <p className={estilos.contagem}>{lista.dados.total} no catálogo</p>}
      </div>
      {lista.situacao === 'erro' && ehSemConexao(lista.erro) ? (
        <IndisponivelOffline titulo="Esta página do catálogo ainda não foi guardada" aoReconectar={lista.tentarDeNovo} />
      ) : lista.situacao === 'erro' ? (
        <MensagemErro
          titulo="Não foi possível carregar os produtos"
          descricao="O catálogo não respondeu. Tente de novo em instantes."
          aoTentarDeNovo={lista.tentarDeNovo}
        />
      ) : (
        <>
          <GradeProdutos rotulo="Todos os produtos" produtos={lista.situacao === 'pronto' ? lista.dados.produtos : undefined} />
          {lista.situacao === 'pronto' && <Paginacao pagina={pagina} totalPaginas={lista.dados.totalPaginas} />}
        </>
      )}
    </section>
  );
}

export function Inicio() {
  const catalogo = useRecurso('vitrine', listarVitrine);
  const produtos = catalogo.situacao === 'pronto' ? catalogo.dados : undefined;
  const vitrine = useMemo(() => (produtos ? montarVitrine(produtos) : undefined), [produtos]);

  if (catalogo.situacao === 'erro') {
    return ehSemConexao(catalogo.erro) ? (
      <IndisponivelOffline titulo="A vitrine ainda não foi guardada" aoReconectar={catalogo.tentarDeNovo} ehTituloDaPagina />
    ) : (
      <MensagemErro
        titulo="Não foi possível carregar a vitrine"
        descricao="O catálogo não respondeu. Tente de novo em instantes."
        aoTentarDeNovo={catalogo.tentarDeNovo}
      />
    );
  }

  return (
    <div className={estilos.inicio}>
      <h1 className="visualmente-oculto">Bazar: ofertas e destaques</h1>
      <CarrosselDestaques produtos={vitrine?.destaques} />
      <Prateleira
        id="ofertas"
        titulo="Ofertas do dia"
        descricao="Os maiores descontos do catálogo agora"
        produtos={vitrine?.ofertas}
        enderecoVerTodos="/ofertas"
      />
      <Prateleira
        id="expressa"
        titulo="Chega amanhã"
        descricao="Entrega em 24 horas"
        produtos={vitrine?.expressa}
      />
      <Prateleira id="avaliados" titulo="Mais bem avaliados" produtos={vitrine?.avaliados} />
      <Prateleira
        id="smartphones"
        titulo="Smartphones"
        produtos={vitrine?.smartphones}
        enderecoVerTodos="/categoria/smartphones"
      />
      <Prateleira id="notebooks" titulo="Notebooks" produtos={vitrine?.notebooks} enderecoVerTodos="/categoria/laptops" />
      <TodosOsProdutos />
    </div>
  );
}
