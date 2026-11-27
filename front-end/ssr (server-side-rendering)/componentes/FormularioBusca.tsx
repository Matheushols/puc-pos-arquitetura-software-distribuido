/*
 * Server component. next/form renders a plain <form method="GET">, the same
 * markup as the MPA project, so the search works without JavaScript. Once the
 * page is hydrated, the router intercepts the submission and swaps only the
 * page content instead of requesting a new document.
 */

import Form from "next/form";

import { DEPARTAMENTOS } from "@/lib/departamentos";
import { COMPRIMENTO_MAXIMO_TERMO } from "@/lib/filtros";
import type { FiltrosBusca } from "@/tipos/dominio";

import estilos from "./FormularioBusca.module.css";

export default function FormularioBusca({ filtros }: { filtros: FiltrosBusca }) {
  return (
    <section className={estilos.faixa} aria-label="Busca no acervo">
      <Form className={`container ${estilos.formulario}`} action="/obras" role="search">
        <div className={`${estilos.campo} ${estilos.campoTermo}`}>
          <label htmlFor="q">Buscar</label>
          <input
            id="q"
            name="q"
            type="search"
            defaultValue={filtros.termo}
            maxLength={COMPRIMENTO_MAXIMO_TERMO}
            placeholder="Artista, título, técnica…"
          />
        </div>
        <div className={estilos.campo}>
          <label htmlFor="departamento">Departamento</label>
          <select id="departamento" name="departamento" defaultValue={filtros.departamento ?? ""}>
            <option value="">Todos os departamentos</option>
            {DEPARTAMENTOS.map((departamento) => (
              <option key={departamento} value={departamento}>
                {departamento}
              </option>
            ))}
          </select>
        </div>
        <button className="button" type="submit">
          Buscar
        </button>
      </Form>
    </section>
  );
}
