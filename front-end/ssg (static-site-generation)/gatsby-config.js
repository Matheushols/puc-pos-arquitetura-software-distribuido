const path = require("path");

/** @type {import('gatsby').GatsbyConfig} */
module.exports = {
  jsxRuntime: "automatic",
  // GitHub Pages serves a project repository under /<repository>/; only applied with --prefix-paths.
  pathPrefix: "/puc-pos-arquitetura-software-distribuido",
  siteMetadata: {
    titulo: "Arquiteturas de Front-end",
    descricao:
      "Quatro arquiteturas de front-end para o mesmo problema: MPA, SPA, SSR e geração estática, comparadas por onde e quando o HTML é produzido.",
    siteUrl: "https://matheushols.github.io",
  },
  plugins: [
    {
      resolve: "gatsby-source-filesystem",
      options: {
        name: "conteudo",
        path: path.join(__dirname, "conteudo"),
      },
    },
    "gatsby-transformer-remark",
  ],
};
