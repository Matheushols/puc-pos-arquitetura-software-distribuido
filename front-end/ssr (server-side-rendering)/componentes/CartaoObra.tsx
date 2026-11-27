import Link from "next/link";

import IndicadorNavegacao from "@/componentes/IndicadorNavegacao";
import MolduraImagem from "@/componentes/MolduraImagem";
import { LARGURA_GRADE } from "@/lib/imagem";
import { legendaDe } from "@/lib/texto";
import type { Obra } from "@/tipos/dominio";

import estilos from "./CartaoObra.module.css";

const TAMANHOS_GRADE = "(max-width: 560px) 50vw, (max-width: 900px) 33vw, 25vw";

export default function CartaoObra({ obra }: { obra: Obra }) {
  const legenda = legendaDe(obra);

  return (
    <Link className={estilos.cartao} href={`/obras/${obra.id}`}>
      {obra.imagem !== null && (
        <span className={estilos.imagem}>
          <MolduraImagem
            imagem={obra.imagem}
            largura={LARGURA_GRADE}
            textoAlternativo={obra.titulo}
            tamanhos={TAMANHOS_GRADE}
          />
        </span>
      )}
      <span className={estilos.titulo}>{obra.titulo}</span>
      {legenda !== "" && <span className={estilos.legenda}>{legenda}</span>}
      <IndicadorNavegacao />
    </Link>
  );
}
