import type { ReactNode } from "react";

import estilos from "./Mensagem.module.css";

interface PropriedadesMensagem {
  sobretitulo: string;
  titulo: string;
  texto: string;
  acoes: ReactNode;
}

// Shared by the 404 and error pages, which only differ in wording and action.
export default function Mensagem({ sobretitulo, titulo, texto, acoes }: PropriedadesMensagem) {
  return (
    <section className={`container ${estilos.mensagem}`}>
      <p className="eyebrow">{sobretitulo}</p>
      <h1 className={estilos.titulo}>{titulo}</h1>
      <p className={estilos.texto}>{texto}</p>
      <div className={estilos.acoes}>{acoes}</div>
    </section>
  );
}
