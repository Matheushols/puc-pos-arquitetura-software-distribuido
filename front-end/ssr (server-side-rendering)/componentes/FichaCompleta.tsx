import { notFound } from "next/navigation";

import FichaMetadados from "@/componentes/FichaMetadados";
import MolduraImagem from "@/componentes/MolduraImagem";
import { buscarFicha } from "@/lib/artic";
import { lerIdObra } from "@/lib/identificador";
import { LARGURA_FICHA } from "@/lib/imagem";

import estilos from "./FichaCompleta.module.css";

const TAMANHOS_FICHA = "(max-width: 900px) 100vw, 58vw";

export default async function FichaCompleta({ parametros }: { parametros: Promise<{ id: string }> }) {
  const id = lerIdObra((await parametros).id);
  const ficha = id === null ? null : await buscarFicha(id);

  if (ficha === null) {
    notFound();
  }

  return (
    <article className={`container ${estilos.ficha}`}>
      <figure className={estilos.midia}>
        {ficha.imagem === null ? (
          <p className={estilos.semImagem}>Reprodução indisponível para esta obra.</p>
        ) : (
          <MolduraImagem
            imagem={ficha.imagem}
            largura={LARGURA_FICHA}
            textoAlternativo={ficha.titulo}
            tamanhos={TAMANHOS_FICHA}
            temPrioridade
          />
        )}
      </figure>

      <FichaMetadados ficha={ficha} />
    </article>
  );
}
