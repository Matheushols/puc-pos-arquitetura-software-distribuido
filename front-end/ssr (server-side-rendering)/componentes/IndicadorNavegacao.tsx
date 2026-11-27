"use client";

/*
 * Client component: the pending state of a navigation exists only in the
 * browser's router. Each link that leads to a dynamic route renders one; only
 * the clicked link becomes pending, and its bar is pinned to the top of the
 * viewport, so many instances look like one global indicator.
 */

import { useLinkStatus } from "next/link";

import estilos from "./IndicadorNavegacao.module.css";

export default function IndicadorNavegacao() {
  const { pending: estaPendente } = useLinkStatus();

  return <span aria-hidden className={estilos.barra} data-pendente={estaPendente} />;
}
