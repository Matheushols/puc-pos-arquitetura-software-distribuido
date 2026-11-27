import Link from "next/link";

import { linhasFicha } from "@/lib/ficha";
import { legendaDe } from "@/lib/texto";
import type { FichaObra } from "@/tipos/dominio";

import estilos from "./FichaMetadados.module.css";

function urlBuscaPorTermo(termo: string): string {
  return `/obras?${new URLSearchParams({ q: termo }).toString()}`;
}

export default function FichaMetadados({ ficha }: { ficha: FichaObra }) {
  const legenda = legendaDe(ficha);

  return (
    <div className={estilos.ficha}>
      <p className="eyebrow">
        <Link href="/obras">Obras</Link>
      </p>
      <h1 className={estilos.titulo}>{ficha.titulo}</h1>
      {legenda !== "" && <p className={estilos.legenda}>{legenda}</p>}

      {ficha.paragrafosDescricao.map((paragrafo, indice) => (
        <p key={indice} className={estilos.texto}>
          {paragrafo}
        </p>
      ))}

      <dl className={estilos.fatos}>
        {linhasFicha(ficha).map((linha) => (
          <div key={linha.rotulo} className={estilos.linha}>
            <dt>{linha.rotulo}</dt>
            <dd>{linha.valor}</dd>
          </div>
        ))}
      </dl>

      {ficha.termos.length > 0 && (
        <>
          <h2 className={estilos.subtitulo}>Termos</h2>
          <ul className={estilos.termos} role="list">
            {ficha.termos.map((termo) => (
              <li key={termo}>
                <Link className={estilos.termo} href={urlBuscaPorTermo(termo)}>
                  {termo}
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}

      <p className={estilos.fonte}>
        <a href={`https://www.artic.edu/artworks/${ficha.id}`}>Ver no site do Art Institute of Chicago</a>
      </p>
    </div>
  );
}
