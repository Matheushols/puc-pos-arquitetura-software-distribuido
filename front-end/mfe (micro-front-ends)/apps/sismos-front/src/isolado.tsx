// Standalone entry: the slice must open on its own port, outside the shell.
import "@mirante/tokens/fontes.css";
import "@mirante/tokens/tokens.css";
import "./isolado.css";
import "./estilos.css";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { Sismos } from "./Sismos";

const raiz = document.getElementById("raiz");

if (raiz) {
  createRoot(raiz).render(
    <StrictMode>
      <Sismos />
    </StrictMode>,
  );
}
