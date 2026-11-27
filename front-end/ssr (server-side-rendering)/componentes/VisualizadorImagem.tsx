"use client";

/*
 * Client component: it needs keyboard, focus and gesture handling. The native
 * <dialog> opened with showModal() traps focus, closes on Escape and returns
 * focus to the trigger, so none of that is reimplemented here.
 *
 * Progressive enhancement: the trigger is a real link to the large IIIF file.
 * Without JavaScript it simply opens the image; with it, the click opens the
 * viewer instead.
 */

import { useRef, useState, type KeyboardEvent, type MouseEvent, type ReactNode } from "react";

import MolduraImagem from "@/componentes/MolduraImagem";
import { LARGURA_AMPLIADA, montarUrlImagem } from "@/lib/imagem";
import type { Imagem } from "@/tipos/dominio";

import estilos from "./VisualizadorImagem.module.css";

interface PropriedadesVisualizadorImagem {
  imagem: Imagem;
  titulo: string;
  children: ReactNode;
}

const TECLAS_AMPLIAR = new Set(["+", "="]);

const TECLAS_REDUZIR = new Set(["-", "_", "0"]);

export default function VisualizadorImagem({ imagem, titulo, children }: PropriedadesVisualizadorImagem) {
  const referenciaDialogo = useRef<HTMLDialogElement>(null);
  const [estaAmpliada, definirAmpliada] = useState(false);
  const urlAmpliada = montarUrlImagem(imagem, LARGURA_AMPLIADA);

  function abrir(evento: MouseEvent<HTMLAnchorElement>) {
    evento.preventDefault();
    definirAmpliada(false);
    referenciaDialogo.current?.showModal();
  }

  function fechar() {
    referenciaDialogo.current?.close();
  }

  function tratarTecla(evento: KeyboardEvent<HTMLDialogElement>) {
    if (TECLAS_AMPLIAR.has(evento.key)) {
      definirAmpliada(true);
    }

    if (TECLAS_REDUZIR.has(evento.key)) {
      definirAmpliada(false);
    }
  }

  return (
    <>
      <a className={estilos.gatilho} href={urlAmpliada} onClick={abrir} aria-haspopup="dialog">
        {children}
        <span className={estilos.dica}>Ampliar imagem</span>
      </a>

      <dialog
        ref={referenciaDialogo}
        className={estilos.dialogo}
        aria-label={`Imagem ampliada: ${titulo}`}
        onKeyDown={tratarTecla}
      >
        <div className={estilos.barra}>
          <p className={estilos.instrucoes}>
            Clique na imagem ou use + e − para aproximar. Esc fecha.
          </p>
          <button type="button" className={estilos.fechar} onClick={fechar}>
            Fechar
          </button>
        </div>
        <div className={estilos.palco} data-ampliada={estaAmpliada}>
          <button
            type="button"
            className={estilos.alternarZoom}
            aria-pressed={estaAmpliada}
            aria-label={estaAmpliada ? "Reduzir imagem" : "Aproximar imagem"}
            onClick={() => definirAmpliada(!estaAmpliada)}
          >
            <MolduraImagem imagem={imagem} largura={LARGURA_AMPLIADA} textoAlternativo={titulo} />
          </button>
        </div>
      </dialog>
    </>
  );
}
