import { graphql } from "gatsby";
import Cabecalho from "../componentes/Cabecalho";
import FaixaAbertura from "../componentes/FaixaAbertura";
import GraficoEixos from "../componentes/GraficoEixos";

const PaginaInicial = ({ data }) => {
  const { site, abertura, projetos } = data;
  const arquiteturas = projetos.nodes.map(({ frontmatter }) => frontmatter);

  return (
    <>
      <div className="campo-escuro">
        <Cabecalho tituloDoSite={site.siteMetadata.titulo} />
      </div>
      <main>
        <div className="campo-escuro">
          <FaixaAbertura titulo={abertura.frontmatter.titulo} textoHtml={abertura.html}>
            <GraficoEixos arquiteturas={arquiteturas} />
          </FaixaAbertura>
        </div>
        <ol>
          {projetos.nodes.map(({ id, frontmatter }) => (
            <li key={id}>
              {frontmatter.arquitetura} · {frontmatter.nome}
            </li>
          ))}
        </ol>
      </main>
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
  }
`;

export default PaginaInicial;
