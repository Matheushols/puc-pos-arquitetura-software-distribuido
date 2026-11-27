import Image from "next/image";
import type { CSSProperties } from "react";

import { alturaPara, montarUrlImagem, proporcaoDe } from "@/lib/imagem";
import type { Imagem } from "@/tipos/dominio";

import estilos from "./MolduraImagem.module.css";

interface PropriedadesMolduraImagem {
  imagem: Imagem;
  largura: number;
  textoAlternativo: string;
  temPrioridade?: boolean;
  tamanhos?: string;
}

function estiloMoldura(imagem: Imagem): CSSProperties {
  return {
    aspectRatio: proporcaoDe(imagem),
    backgroundImage: imagem.miniaturaEmbutida === null ? undefined : `url(${imagem.miniaturaEmbutida})`,
  };
}

export default function MolduraImagem({
  imagem,
  largura,
  textoAlternativo,
  temPrioridade = false,
  tamanhos,
}: PropriedadesMolduraImagem) {
  return (
    <span className={estilos.moldura} style={estiloMoldura(imagem)}>
      <Image
        src={montarUrlImagem(imagem, largura)}
        alt={imagem.textoAlternativo ?? textoAlternativo}
        width={largura}
        height={alturaPara(imagem, largura) ?? largura}
        sizes={tamanhos}
        preload={temPrioridade}
        loading={temPrioridade ? "eager" : "lazy"}
        // The IIIF server sits behind a Cloudflare bot check that answers 403 to
        // server-side requests, so the framework optimizer cannot fetch the file.
        // The browser requests the exact width from IIIF directly instead.
        unoptimized
      />
    </span>
  );
}
