import AvisoSemScript from "./AvisoSemScript";

import estilos from "./Esqueleto.module.css";

const LINHAS_FICHA = 6;

export default function EsqueletoFicha() {
  return (
    <div data-esqueleto role="status" className={`container ${estilos.ficha}`}>
      <span className="visually-hidden">Carregando obra…</span>
      <AvisoSemScript />
      <span className={`${estilos.bloco} ${estilos.imagemFicha}`} />
      <div>
        <span className={`${estilos.bloco} ${estilos.tituloFicha}`} />
        {Array.from({ length: LINHAS_FICHA }, (_, indice) => (
          <span key={indice} className={`${estilos.bloco} ${estilos.linhaTexto}`} />
        ))}
      </div>
    </div>
  );
}
