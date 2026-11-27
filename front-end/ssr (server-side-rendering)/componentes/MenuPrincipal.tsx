"use client";

/*
 * Client component: the root layout persists across client-side navigations,
 * so the server never re-renders it and cannot know the current path. Only the
 * router state in the browser can mark the active item.
 */

import Link from "next/link";
import { usePathname } from "next/navigation";

import { ITENS_MENU } from "@/lib/site";

import estilos from "./MenuPrincipal.module.css";

function estaAtivo(caminhoAtual: string, caminhoItem: string): boolean {
  if (caminhoItem === "/") {
    return caminhoAtual === "/";
  }

  return caminhoAtual === caminhoItem || caminhoAtual.startsWith(`${caminhoItem}/`);
}

export default function MenuPrincipal() {
  const caminhoAtual = usePathname();

  return (
    <nav aria-label="Principal">
      <ul className={estilos.menu}>
        {ITENS_MENU.map((item) => (
          <li key={item.caminho}>
            <Link
              className={estilos.link}
              href={item.caminho}
              aria-current={estaAtivo(caminhoAtual, item.caminho) ? "page" : undefined}
            >
              {item.rotulo}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
