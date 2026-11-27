import Link from "next/link";

import IndicadorNavegacao from "@/componentes/IndicadorNavegacao";
import { ITENS_MENU } from "@/lib/site";

import estilos from "./ListaMenu.module.css";

// Pure markup shared by the prerendered fallback (no active item) and the client menu.
export default function ListaMenu({ segmentoAtivo }: { segmentoAtivo: string | null | undefined }) {
  return (
    <nav aria-label="Principal">
      <ul className={estilos.menu}>
        {ITENS_MENU.map((item) => (
          <li key={item.caminho}>
            <Link
              className={estilos.link}
              href={item.caminho}
              aria-current={item.segmento === segmentoAtivo ? "page" : undefined}
            >
              {item.rotulo}
              <IndicadorNavegacao />
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
