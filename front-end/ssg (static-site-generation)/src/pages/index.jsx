import { graphql } from "gatsby";

const PaginaInicial = ({ data }) => (
  <main>
    <h1>Arquiteturas de Front-end</h1>
    <ol>
      {data.projetos.nodes.map(({ id, frontmatter }) => (
        <li key={id}>
          {frontmatter.arquitetura} · {frontmatter.nome}
        </li>
      ))}
    </ol>
  </main>
);

export const query = graphql`
  query PaginaInicial {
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
