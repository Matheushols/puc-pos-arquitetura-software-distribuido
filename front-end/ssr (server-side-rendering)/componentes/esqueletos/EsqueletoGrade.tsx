import AvisoSemScript from "./AvisoSemScript";

import estilos from "./Esqueleto.module.css";

// Uneven heights hint at the real contact sheet, where each image keeps its proportion.
const ALTURAS_CARTOES = ["18rem", "13rem", "16rem", "12rem", "15rem", "19rem", "12rem", "17rem"];

export default function EsqueletoGrade({ rotulo = "Carregando obras" }: { rotulo?: string }) {
  return (
    <div data-esqueleto role="status">
      <span className="visually-hidden">{rotulo}…</span>
      <AvisoSemScript />
      <div className={estilos.faixaBusca} />
      <div className={`container ${estilos.secao}`}>
        <div className={estilos.cabecalho}>
          <span className={`${estilos.bloco} ${estilos.titulo}`} />
          <span className={`${estilos.bloco} ${estilos.contagem}`} />
        </div>
        <div className={estilos.grade}>
          {ALTURAS_CARTOES.map((altura, indice) => (
            <div key={indice} className={estilos.cartao}>
              <span className={estilos.bloco} style={{ height: altura }} />
              <span className={`${estilos.bloco} ${estilos.linhaTexto}`} />
              <span className={`${estilos.bloco} ${estilos.linhaTexto} ${estilos.linhaCurta}`} />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
