// Entry loaded by the shell: exposes the three single-spa lifecycles and nothing else.
import React from "react";
import ReactDOMClient from "react-dom/client";
import singleSpaReact from "single-spa-react";
import estilos from "./estilos.css?inline";
import { Sismos } from "./Sismos";

const ciclo = singleSpaReact({
  React,
  ReactDOMClient,
  rootComponent: Sismos,
  errorBoundary: () => (
    <p className="sismos-falha" role="alert">
      O módulo de sismos encontrou um erro e foi interrompido.
    </p>
  ),
});

// The slice owns its CSS: it enters with the mount and leaves with the unmount,
// so nothing of this slice stays behind in the shell's document.
let folhaDeEstilo: HTMLStyleElement | null = null;

function injetarEstilos(): void {
  folhaDeEstilo = document.createElement("style");
  folhaDeEstilo.dataset.estilosDe = "sismos";
  folhaDeEstilo.textContent = estilos;
  document.head.append(folhaDeEstilo);
}

function removerEstilos(): void {
  folhaDeEstilo?.remove();
  folhaDeEstilo = null;
}

export const bootstrap = ciclo.bootstrap;

export async function mount(props: Parameters<typeof ciclo.mount>[0]) {
  injetarEstilos();
  return ciclo.mount(props);
}

export async function unmount(props: Parameters<typeof ciclo.unmount>[0]) {
  await ciclo.unmount(props);
  removerEstilos();
}
