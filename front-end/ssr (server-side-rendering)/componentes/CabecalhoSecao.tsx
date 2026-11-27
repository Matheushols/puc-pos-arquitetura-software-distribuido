import type { ReactNode } from "react";

import estilos from "./CabecalhoSecao.module.css";

interface PropriedadesCabecalhoSecao {
  titulo: string;
  nivel?: "h1" | "h2";
  idTitulo?: string;
  children?: ReactNode;
}

export default function CabecalhoSecao({ titulo, nivel = "h2", idTitulo, children }: PropriedadesCabecalhoSecao) {
  const Titulo = nivel;

  return (
    <div className={estilos.cabecalho}>
      <Titulo className={estilos.titulo} id={idTitulo}>
        {titulo}
      </Titulo>
      {children}
    </div>
  );
}
