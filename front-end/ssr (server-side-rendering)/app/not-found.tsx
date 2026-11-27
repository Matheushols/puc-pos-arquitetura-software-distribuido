import type { Metadata } from "next";
import Link from "next/link";

import Mensagem from "@/componentes/Mensagem";
import TrechoTransmitido from "@/componentes/TrechoTransmitido";

export const metadata: Metadata = {
  title: "Página não encontrada",
};

export default function NaoEncontrada() {
  return (
    <TrechoTransmitido>
      <Mensagem
        sobretitulo="Erro 404"
        titulo="Página não encontrada"
        texto="O endereço pedido não existe."
        acoes={
          <Link className="button" href="/obras">
            Voltar para as obras
          </Link>
        }
      />
    </TrechoTransmitido>
  );
}
