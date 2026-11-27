"use client";

/*
 * Client component: the root layout persists across client-side navigations,
 * so the server never re-renders it and cannot know the current route. Only the
 * router state in the browser can mark the active item.
 */

import { useSelectedLayoutSegment } from "next/navigation";

import ListaMenu from "@/componentes/ListaMenu";

export default function MenuPrincipal() {
  return <ListaMenu segmentoAtivo={useSelectedLayoutSegment()} />;
}
