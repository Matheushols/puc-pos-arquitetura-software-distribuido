import { useState } from "react";
import * as estilos from "./TabelaComparativa.module.css";

// The only stateful component on the page. Everything it shows is already in the
// static HTML; hydration only adds the column highlight on top of it.
const TabelaComparativa = ({ titulo, textoHtml, colunas, linhas }) => {
  const [colunaDestacada, setColunaDestacada] = useState(null);

  const alternarDestaque = (indice) => {
    setColunaDestacada((atual) => (atual === indice ? null : indice));
  };

  const classeDaCelula = (indice) => (indice === colunaDestacada ? estilos.destacada : undefined);

  return (
    <section id="comparacao" className="campo-claro" aria-labelledby="titulo-comparacao">
      <div className={`conteudo ${estilos.secao}`}>
        <h2 id="titulo-comparacao" className={estilos.titulo}>
          {titulo}
        </h2>
        {/* The HTML comes from our own versioned Markdown, rendered at build time. */}
        <div className={estilos.texto} dangerouslySetInnerHTML={{ __html: textoHtml }} />
        <p className={estilos.instrucao}>Escolha uma coluna para destacá-la.</p>
        {/* Focusable scroll region so keyboard users can scroll the table on narrow screens. */}
        <div className={estilos.rolagem} role="region" aria-labelledby="titulo-comparacao" tabIndex={0}>
          <table className={estilos.tabela} aria-labelledby="titulo-comparacao">
            <thead>
              <tr>
                <td />
                {colunas.map((coluna, indice) => (
                  <th key={coluna} scope="col" className={classeDaCelula(indice)}>
                    <button
                      type="button"
                      className={estilos.botao}
                      aria-pressed={indice === colunaDestacada}
                      onClick={() => alternarDestaque(indice)}
                    >
                      {coluna}
                    </button>
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {linhas.map(({ criterio, valores }) => (
                <tr key={criterio}>
                  <th scope="row">{criterio}</th>
                  {valores.map((valor, indice) => (
                    <td key={colunas[indice]} className={classeDaCelula(indice)}>
                      {valor}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  );
};

export default TabelaComparativa;
