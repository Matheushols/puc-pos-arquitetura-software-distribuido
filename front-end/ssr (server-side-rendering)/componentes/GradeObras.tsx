import CartaoObra from "@/componentes/CartaoObra";
import type { Obra } from "@/tipos/dominio";

import estilos from "./GradeObras.module.css";

export default function GradeObras({ obras }: { obras: Obra[] }) {
  return (
    <ul className={estilos.grade} role="list">
      {obras.map((obra) => (
        <li key={obra.id} className={estilos.item}>
          <CartaoObra obra={obra} />
        </li>
      ))}
    </ul>
  );
}
