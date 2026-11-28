import { graphql, useStaticQuery, withPrefix } from "gatsby";

// Everything here is written into the HTML at build time, so crawlers and link
// previews read exactly this, with no JavaScript involved.
const Metadados = ({ titulo, descricao }) => {
  const { site } = useStaticQuery(graphql`
    query Metadados {
      site {
        siteMetadata {
          titulo
          descricao
          siteUrl
        }
      }
    }
  `);

  const { siteMetadata } = site;
  const tituloFinal = titulo ? `${titulo} · ${siteMetadata.titulo}` : siteMetadata.titulo;
  const descricaoFinal = descricao ?? siteMetadata.descricao;
  const enderecoCanonico = `${siteMetadata.siteUrl}${withPrefix("/")}`;

  return (
    <>
      <title>{tituloFinal}</title>
      <meta name="description" content={descricaoFinal} />
      <link rel="canonical" href={enderecoCanonico} />
      <link rel="icon" type="image/svg+xml" href={withPrefix("/favicon.svg")} />
      <meta name="theme-color" content="#161C30" />
      <meta property="og:type" content="website" />
      <meta property="og:locale" content="pt_BR" />
      <meta property="og:title" content={tituloFinal} />
      <meta property="og:description" content={descricaoFinal} />
      <meta property="og:url" content={enderecoCanonico} />
      <meta name="twitter:card" content="summary" />
      <meta name="twitter:title" content={tituloFinal} />
      <meta name="twitter:description" content={descricaoFinal} />
    </>
  );
};

export default Metadados;
