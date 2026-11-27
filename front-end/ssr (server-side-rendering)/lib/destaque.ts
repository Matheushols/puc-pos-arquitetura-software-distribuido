import "server-only";

import { connection } from "next/server";

import { buscarFicha } from "@/lib/artic";
import type { FichaObra } from "@/tipos/dominio";

// Same curated list as the MPA project, so the home page shows the same artwork on the same day.
const IDS_EM_DESTAQUE = [27992, 28560, 111628, 6565, 16568, 20684, 28067];

const MILISSEGUNDOS_POR_DIA = 86_400_000;

export const QUANTIDADE_RECENTES = 8;

function diaDoAno(data: Date): number {
  const inicioDoAno = Date.UTC(data.getUTCFullYear(), 0, 1);

  return Math.floor((data.getTime() - inicioDoAno) / MILISSEGUNDOS_POR_DIA);
}

function idObraDoDia(data: Date): number {
  return IDS_EM_DESTAQUE[diaDoAno(data) % IDS_EM_DESTAQUE.length];
}

// The choice depends on the current date, so it is deferred to the request instead of frozen at build time.
export async function buscarDestaqueDoDia(): Promise<FichaObra | null> {
  await connection();

  return buscarFicha(idObraDoDia(new Date()));
}
