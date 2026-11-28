import * as estilos from "./Cabecalho.module.css";

const Cabecalho = ({ tituloDoSite }) => (
  <header className={`conteudo ${estilos.cabecalho}`}>
    <a className={estilos.marca} href="#inicio">
      {tituloDoSite}
    </a>
    <nav aria-label="Seções da página">
      <ul className={estilos.navegacao}>
        <li>
          <a href="#projetos">Projetos</a>
        </li>
        <li>
          <a href="#comparacao">Comparação</a>
        </li>
      </ul>
    </nav>
  </header>
);

export default Cabecalho;
