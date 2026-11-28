import CardProjeto from "./CardProjeto";
import * as estilos from "./SecaoProjetos.module.css";

const SecaoProjetos = ({ projetos }) => (
  <section id="projetos" className="campo-claro" aria-labelledby="titulo-projetos">
    <div className={`conteudo ${estilos.secao}`}>
      <h2 id="titulo-projetos" className={estilos.titulo}>
        A série, na ordem em que foi feita
      </h2>
      {projetos.map(({ id, frontmatter, html }) => (
        <CardProjeto key={id} projeto={frontmatter} descricaoHtml={html} />
      ))}
    </div>
  </section>
);

export default SecaoProjetos;
