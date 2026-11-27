"use client";

/*
 * Client component because the framework requires it: an error boundary is a
 * React feature that lives in the browser, and the retry runs there. It sits
 * inside the root layout, so the header and the menu stay usable while the
 * API is down.
 */

import Link from "next/link";

import Mensagem from "@/componentes/Mensagem";

export default function ErroAcervo({ retry }: { error: unknown; retry: () => void }) {
  return (
    <Mensagem
      sobretitulo="Falha na API"
      titulo="O acervo não respondeu"
      texto="A API do Art Institute of Chicago está fora do ar ou lenta demais. Tente de novo em alguns instantes."
      acoes={
        <>
          <button className="button" type="button" onClick={retry}>
            Tentar de novo
          </button>
          <Link href="/">Voltar para o início</Link>
        </>
      }
    />
  );
}
