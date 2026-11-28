import { formatarData } from "../utils/formatarData";
import * as estilos from "./CardProjeto.module.css";

const DIGITOS_DA_NUMERACAO = 2;
const FORMATO_NUMERO = new Intl.NumberFormat("pt-BR");

function numerar(ordem) {
  return String(ordem).padStart(DIGITOS_DA_NUMERACAO, "0");
}

const DadosIndisponiveis = () => (
  <p className={estilos.indisponivel}>Dados do GitHub indisponíveis neste build.</p>
);

const DadosDoRepositorio = ({ repositorio }) => (
  <>
    <p className={estilos.numeros}>
      <span>
        ★ {FORMATO_NUMERO.format(repositorio.estrelas)}
        <span className={estilos.legenda}> estrelas</span>
      </span>
      <span>
        {FORMATO_NUMERO.format(repositorio.forks)}
        <span className={estilos.legenda}> forks</span>
      </span>
    </p>
    {repositorio.ultimoCommit && (
      <p className={estilos.legenda}>
        último commit em <time dateTime={repositorio.ultimoCommit}>{formatarData(repositorio.ultimoCommit)}</time>
      </p>
    )}
    <a className={estilos.link} href={repositorio.url}>
      ver no repositório
    </a>
  </>
);

const CardProjeto = ({ projeto, descricaoHtml }) => {
  const { ordem, ancora, nome, arquitetura, stack, repositorio } = projeto;
  const idDoTitulo = `titulo-${ancora}`;

  return (
    <article id={ancora} className={estilos.faixa} aria-labelledby={idDoTitulo}>
      <span className={estilos.numero} aria-hidden="true">
        {numerar(ordem)}
      </span>
      <div className={estilos.texto}>
        <p className={estilos.arquitetura}>
          {arquitetura} · {stack}
        </p>
        <h3 id={idDoTitulo} className={estilos.nome}>
          {nome}
        </h3>
        {/* The HTML comes from our own versioned Markdown, rendered at build time. */}
        <div className={estilos.descricao} dangerouslySetInnerHTML={{ __html: descricaoHtml }} />
      </div>
      <div className={estilos.dados}>
        {repositorio ? <DadosDoRepositorio repositorio={repositorio} /> : <DadosIndisponiveis />}
      </div>
    </article>
  );
};

export default CardProjeto;
