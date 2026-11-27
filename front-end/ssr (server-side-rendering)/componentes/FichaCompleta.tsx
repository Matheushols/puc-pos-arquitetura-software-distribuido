import { notFound } from "next/navigation";

import FichaMetadados from "@/componentes/FichaMetadados";
import MolduraImagem from "@/componentes/MolduraImagem";
import TrechoTransmitido from "@/componentes/TrechoTransmitido";
import VisualizadorImagem from "@/componentes/VisualizadorImagem";
import { buscarFichaPorSegmento } from "@/lib/artic";
import { LARGURA_FICHA } from "@/lib/imagem";

import estilos from "./FichaCompleta.module.css";

const TAMANHOS_FICHA = "(max-width: 900px) 100vw, 58vw";

export default async function FichaCompleta({ parametros }: { parametros: Promise<{ id: string }> }) {
  const ficha = await buscarFichaPorSegmento((await parametros).id);

  if (ficha === null) {
    notFound();
  }

  return (
    <TrechoTransmitido>
      <article className={`container ${estilos.ficha}`}>
        <figure className={estilos.midia}>
          {ficha.imagem === null ? (
            <p className={estilos.semImagem}>Reprodução indisponível para esta obra.</p>
          ) : (
            <VisualizadorImagem imagem={ficha.imagem} titulo={ficha.titulo}>
              <MolduraImagem
                imagem={ficha.imagem}
                largura={LARGURA_FICHA}
                textoAlternativo={ficha.titulo}
                tamanhos={TAMANHOS_FICHA}
                temPrioridade
              />
            </VisualizadorImagem>
          )}
        </figure>

        <FichaMetadados ficha={ficha} />
      </article>
    </TrechoTransmitido>
  );
}
