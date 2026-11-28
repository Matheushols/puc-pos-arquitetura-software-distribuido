import { graphql } from "gatsby";
import Cabecalho from "../componentes/Cabecalho";
import FaixaAbertura from "../componentes/FaixaAbertura";

const PaginaInicial = ({ data }) => {
  const { site, abertura, projetos } = data;

  return (
    <>
      <div className="campo-escuro">
        <Cabecalho tituloDoSite={site.siteMetadata.titulo} />
        <main>
          <FaixaAbertura titulo={abertura.frontmatter.titulo} textoHtml={abertura.html} />
        </main>
      </div>
      <ol>
        {projetos.nodes.map(({ id, frontmatter }) => (
          <li key={id}>
            {frontmatter.arquitetura} · {frontmatter.nome}
          </li>
        ))}
      </ol>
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
