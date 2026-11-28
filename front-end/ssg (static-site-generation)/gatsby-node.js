// Explicit types keep the schema stable even if a Markdown file omits a field,
// instead of relying on Gatsby's inference from whatever files exist today.
exports.createSchemaCustomization = ({ actions }) => {
  actions.createTypes(`
    type MarkdownRemark implements Node {
      frontmatter: Frontmatter!
    }

    type Frontmatter {
      ordem: Int
      ancora: String
      nome: String
      arquitetura: String
      stack: String
      pasta: String
    }
  `);
};
