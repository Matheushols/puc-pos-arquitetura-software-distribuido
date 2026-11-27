"use client";

/*
 * Client component: focus is browser state. A full page load starts focus at
 * the top of the document, but a client-side navigation swaps the content and
 * leaves focus on <body>, so a keyboard user would start over from the header.
 * After each client navigation, focus moves to <main> instead; on the initial
 * load nothing happens, keeping the native behavior and the skip link.
 *
 * The key includes the query string, so pagination and searches count too.
 */

import { usePathname, useSearchParams } from "next/navigation";
import { useEffect, useRef } from "react";

const ID_CONTEUDO = "conteudo";

export default function FocoNaNavegacao() {
  const caminho = usePathname();
  const consulta = useSearchParams().toString();
  const chave = `${caminho}?${consulta}`;
  const chaveAnterior = useRef(chave);

  useEffect(() => {
    if (chaveAnterior.current === chave) {
      return;
    }

    chaveAnterior.current = chave;
    document.getElementById(ID_CONTEUDO)?.focus({ preventScroll: true });
  }, [chave]);

  return null;
}
