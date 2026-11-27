import Link from "next/link";

import Mensagem from "@/componentes/Mensagem";
import TrechoTransmitido from "@/componentes/TrechoTransmitido";

/*
 * Rendered by notFound() inside the streamed boundary. The status line has
 * already gone out with the shell, so the response keeps 200 and Next.js adds
 * a noindex tag instead: a direct cost of streaming the detail page.
 */
export default function ObraNaoEncontrada() {
  return (
    <TrechoTransmitido>
      <Mensagem
        sobretitulo="Erro 404"
        titulo="Obra não encontrada"
        texto="A obra pedida não existe ou não faz mais parte do acervo publicado."
        acoes={
          <Link className="button" href="/obras">
            Voltar para as obras
          </Link>
        }
      />
    </TrechoTransmitido>
  );
}
