import { useEffect, useState } from "react";
import { buscarSismos, type Filtro, type RespostaSismos } from "./api";

// Matches the service cache, which matches how often the USGS regenerates the feed.
const intervaloDeAtualizacaoMs = 60_000;

export type EstadoDosSismos =
  | { situacao: "carregando"; dados: RespostaSismos | null }
  | { situacao: "pronto"; dados: RespostaSismos }
  | { situacao: "erro"; dados: RespostaSismos | null };

export function useSismos(filtro: Filtro) {
  const [estado, setEstado] = useState<EstadoDosSismos>({ situacao: "carregando", dados: null });
  const [tentativa, setTentativa] = useState(0);
  const { magnitude, janela } = filtro;

  useEffect(() => {
    const controle = new AbortController();

    async function carregar() {
      setEstado((anterior) => ({ situacao: "carregando", dados: anterior.dados }));
      try {
        const dados = await buscarSismos({ magnitude, janela }, controle.signal);
        setEstado({ situacao: "pronto", dados });
      } catch {
        if (controle.signal.aborted) return;
        setEstado((anterior) => ({ situacao: "erro", dados: anterior.dados }));
      }
    }

    carregar();
    const intervalo = window.setInterval(carregar, intervaloDeAtualizacaoMs);
    return () => {
      controle.abort();
      window.clearInterval(intervalo);
    };
  }, [magnitude, janela, tentativa]);

  return { estado, tentarDeNovo: () => setTentativa((valor) => valor + 1) };
}
