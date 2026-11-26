import { Link } from 'react-router';
import { Cabecalho } from '../componentes/Cabecalho/Cabecalho';
import { useTituloEFoco } from '../hooks/useTituloEFoco';
import estilos from './Pagina.module.css';

/** Loaded on demand with lazy() + Suspense: watch its chunk arrive in the Network tab. */
export default function Sobre() {
  const titulo = useTituloEFoco<HTMLHeadingElement>('Sobre');

  return (
    <>
      <Cabecalho />
      <main className={estilos.pagina}>
        <h1 ref={titulo} tabIndex={-1}>
          Sobre o Epicentro
        </h1>
        <p className={estilos.introducao}>
          Um painel de monitoramento sísmico construído para demonstrar a arquitetura Single Page
          Application: o navegador baixa a aplicação uma vez, assume o roteamento e passa a trocar só
          os pedaços da tela que mudaram.
        </p>

        <section>
          <h2>Por que uma SPA aqui</h2>
          <ul>
            <li>
              <strong>A sessão acumula estado.</strong> Filtro, enquadramento do mapa e evento aberto
              são trabalho que uma recarga destruiria.
            </li>
            <li>
              <strong>O dado muda enquanto você olha.</strong> O feed do USGS é regenerado a cada
              minuto, e eventos novos entram sem interromper quem está olhando.
            </li>
            <li>
              <strong>SEO é irrelevante.</strong> É uma ferramenta, não conteúdo a ser encontrado por
              buscadores.
            </li>
          </ul>
        </section>

        <section>
          <h2>Onde cada estado mora</h2>
          <dl className={estilos.definicoes}>
            <dt>Lista de sismos e detalhe</dt>
            <dd>TanStack Query: é cache de dados do servidor, com validade e revalidação.</dd>
            <dt>Evento selecionado</dt>
            <dd>Parâmetro de rota, para ser compartilhável e sobreviver ao botão voltar.</dd>
            <dt>Filtros</dt>
            <dd>Query string: o link reproduz a tela inteira.</dd>
            <dt>Enquadramento do mapa</dt>
            <dd>Estado local do mapa: só interessa a ele.</dd>
            <dt>Limiares, unidades e regiões</dt>
            <dd>Store Flux com Context e useReducer, persistido em localStorage.</dd>
          </dl>
        </section>

        <section>
          <h2>Como comprovar</h2>
          <ol>
            <li>Na aba Rede, navegue entre as rotas: nenhuma requisição do tipo document.</li>
            <li>Veja o código-fonte com Ctrl+U: uma div vazia.</li>
            <li>Abra um evento: o mapa não pisca nem se reposiciona.</li>
            <li>Ao entrar nesta página, um arquivo JavaScript novo foi baixado agora.</li>
            <li>Desligue a rede: o último dado permanece, com a hora da última atualização.</li>
          </ol>
        </section>

        <section>
          <h2>Créditos</h2>
          <p>
            Dados sísmicos do United States Geological Survey, de domínio público. Mapa base da
            OpenFreeMap, com dados do OpenStreetMap e de seus colaboradores, sob ODbL. Projeto
            acadêmico, sem vínculo com nenhuma das instituições.
          </p>
        </section>

        <Link to="/" className={estilos.voltar}>
          ← Voltar ao painel
        </Link>
      </main>
    </>
  );
}
