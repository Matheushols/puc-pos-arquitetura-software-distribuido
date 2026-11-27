import Link from "next/link";

import MolduraImagem from "@/componentes/MolduraImagem";
import { LARGURA_FICHA } from "@/lib/imagem";
import { legendaDe } from "@/lib/texto";
import type { Imagem, Obra } from "@/tipos/dominio";

import estilos from "./DestaqueObra.module.css";

const TAMANHOS_DESTAQUE = "(max-width: 900px) 100vw, 55vw";

export default function DestaqueObra({ obra, imagem }: { obra: Obra; imagem: Imagem }) {
  const legenda = legendaDe(obra);
  const caminhoFicha = `/obras/${obra.id}`;

  return (
    <section className={estilos.destaque} aria-labelledby="destaque-titulo">
      <div className={`container ${estilos.interno}`}>
        <Link className={estilos.passePartout} href={caminhoFicha}>
          <MolduraImagem
            imagem={imagem}
            largura={LARGURA_FICHA}
            textoAlternativo={obra.titulo}
            tamanhos={TAMANHOS_DESTAQUE}
            temPrioridade
          />
        </Link>
        <div>
          <p className="eyebrow">Obra do dia</p>
          <h2 className={estilos.titulo} id="destaque-titulo">
            {obra.titulo}
          </h2>
          {legenda !== "" && <p className={estilos.legenda}>{legenda}</p>}
          <Link className="button" href={caminhoFicha}>
            Ver a ficha completa
          </Link>
        </div>
      </div>
    </section>
  );
}
