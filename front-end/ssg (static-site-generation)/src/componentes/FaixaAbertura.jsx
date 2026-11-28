import * as estilos from "./FaixaAbertura.module.css";

const FaixaAbertura = ({ titulo, textoHtml, children }) => (
  <section id="inicio" className={`conteudo ${estilos.faixa}`} aria-labelledby="titulo-abertura">
    <h1 id="titulo-abertura" className={estilos.titulo}>
      {titulo}
    </h1>
    {/* The HTML comes from our own versioned Markdown, rendered at build time. */}
    <div className={estilos.contexto} dangerouslySetInnerHTML={{ __html: textoHtml }} />
    {children}
  </section>
);

export default FaixaAbertura;
