const path = require("path");

/** @type {import('gatsby').GatsbyConfig} */
module.exports = {
  jsxRuntime: "automatic",
  siteMetadata: {
    titulo: "Arquiteturas de Front-end",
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
