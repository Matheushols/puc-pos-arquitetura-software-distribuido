const { buscarDadosDaSerie } = require("./fontes/github");

const TIPO_REPOSITORIO = "RepositorioGithub";

const REPOSITORIO_DA_SERIE = "Matheushols/puc-pos-arquitetura-software-distribuido";

const PASTAS_DA_SERIE = [
  "front-end/mpa (multi-page-application)",
  "front-end/spa (single-page-application)",
  "front-end/ssr (server-side-rendering)",
  "front-end/ssg (static-site-generation)",
];

// Explicit types keep the schema stable even when the API returns nothing,
// instead of relying on Gatsby's inference from whatever nodes exist in this build.
exports.createSchemaCustomization = ({ actions }) => {
  actions.createTypes(`
    type MarkdownRemark implements Node {
      frontmatter: Frontmatter!
    }

    type Frontmatter {
      titulo: String
      ordem: Int
      ancora: String
      nome: String
      arquitetura: String
      stack: String
      pasta: String
      repositorio: ${TIPO_REPOSITORIO} @link(by: "pasta", from: "pasta")
      colunas: [String!]
      linhas: [LinhaComparativa!]
    }

    type LinhaComparativa {
      criterio: String!
      valores: [String!]!
    }

    type ${TIPO_REPOSITORIO} implements Node {
      pasta: String!
      nomeCompleto: String
      descricao: String
      estrelas: Int
      forks: Int
      linguagem: String
      ultimoCommit: Date @dateformat
      url: String
    }
  `);
};

// The GitHub API is queried here, once per build; no visitor ever triggers a request to it.
exports.sourceNodes = async ({ actions, createNodeId, createContentDigest, reporter }) => {
  const dadosDaSerie = await buscarDadosDaSerie({
    repositorio: REPOSITORIO_DA_SERIE,
    pastas: PASTAS_DA_SERIE,
    aoFalhar: (mensagem) => reporter.warn(mensagem),
  });

  dadosDaSerie.forEach((dadosDaPasta) => {
    actions.createNode({
      ...dadosDaPasta,
      id: createNodeId(`${TIPO_REPOSITORIO}-${dadosDaPasta.pasta}`),
      internal: {
        type: TIPO_REPOSITORIO,
        contentDigest: createContentDigest(dadosDaPasta),
      },
    });
  });
};
