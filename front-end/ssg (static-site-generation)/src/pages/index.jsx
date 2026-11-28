import { graphql } from "gatsby";
import Cabecalho from "../componentes/Cabecalho";
import FaixaAbertura from "../componentes/FaixaAbertura";
import GraficoEixos from "../componentes/GraficoEixos";
import Metadados from "../componentes/Metadados";
import SecaoProjetos from "../componentes/SecaoProjetos";
import Rodape from "../componentes/Rodape";
import TabelaComparativa from "../componentes/TabelaComparativa";

const PaginaInicial = ({ data }) => {
  const { site, siteBuildMetadata, abertura, projetos, comparacao } = data;
  const arquiteturas = projetos.nodes.map(({ frontmatter }) => frontmatter);

  return (
    <>
      <a className="pular-para-conteudo" href="#conteudo-principal">
        Pular para o conteúdo
      </a>
      <div className="campo-escuro">
        <Cabecalho tituloDoSite={site.siteMetadata.titulo} />
      </div>
      <main id="conteudo-principal" tabIndex={-1}>
        <div className="campo-escuro">
          <FaixaAbertura titulo={abertura.frontmatter.titulo} textoHtml={abertura.html}>
            <GraficoEixos arquiteturas={arquiteturas} />
          </FaixaAbertura>
        </div>
        <SecaoProjetos projetos={projetos.nodes} />
        <TabelaComparativa
          titulo={comparacao.frontmatter.titulo}
          textoHtml={comparacao.html}
          colunas={comparacao.frontmatter.colunas}
          linhas={comparacao.frontmatter.linhas}
        />
      </main>
      <Rodape momentoDoBuild={siteBuildMetadata.buildTime} />
    </>
  );
};

export const query = graphql`
  query PaginaInicial {
    site {
      siteMetadata {
        titulo
      }
    }
    siteBuildMetadata {
      buildTime
    }
    abertura: markdownRemark(fileAbsolutePath: { regex: "/conteudo/pagina/abertura.md$/" }) {
      frontmatter {
        titulo
      }
      html
    }
    projetos: allMarkdownRemark(
      filter: { fileAbsolutePath: { regex: "/conteudo/projetos/" } }
      sort: { frontmatter: { ordem: ASC } }
    ) {
      nodes {
        id
        frontmatter {
          ordem
          ancora
          nome
          arquitetura
          stack
          pasta
          repositorio {
            estrelas
            forks
            ultimoCommit
            url
          }
        }
        html
      }
    }
    comparacao: markdownRemark(fileAbsolutePath: { regex: "/conteudo/pagina/comparacao.md$/" }) {
      frontmatter {
        titulo
        colunas
        linhas {
          criterio
          valores
        }
      }
      html
    }
  }
`;

export const Head = () => <Metadados />;

export default PaginaInicial;
