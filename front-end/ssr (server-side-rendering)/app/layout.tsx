import type { Metadata } from "next";
import { Archivo } from "next/font/google";
import type { ReactNode } from "react";

import Cabecalho from "@/componentes/Cabecalho";
import RevelacaoSemScript from "@/componentes/RevelacaoSemScript";
import Rodape from "@/componentes/Rodape";
import { DESCRICAO_APLICACAO, NOME_APLICACAO } from "@/lib/site";

import "./globals.css";

// Self-hosted at build time: no request to Google at runtime, and the width axis stays available.
const archivo = Archivo({
  subsets: ["latin"],
  axes: ["wdth"],
  display: "swap",
  variable: "--fonte-archivo",
});

export const metadata: Metadata = {
  title: {
    default: `${NOME_APLICACAO} — Art Institute of Chicago`,
    template: `%s · ${NOME_APLICACAO}`,
  },
  description: DESCRICAO_APLICACAO,
  icons: { icon: "/favicon.svg" },
  openGraph: {
    type: "website",
    siteName: NOME_APLICACAO,
  },
};

export default function LayoutRaiz({ children }: { children: ReactNode }) {
  return (
    <html lang="pt-BR" className={archivo.variable}>
      <body>
        <RevelacaoSemScript />
        <a className="skip-link" href="#conteudo">
          Pular para o conteúdo
        </a>
        <Cabecalho />
        <main id="conteudo" tabIndex={-1}>
          {children}
        </main>
        <Rodape />
      </body>
    </html>
  );
}
