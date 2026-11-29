// Entry loaded by the shell: exposes the three single-spa lifecycles and nothing else.
import singleSpaVue from "single-spa-vue";
import { createApp, h } from "vue";
import PainelAcervo from "./PainelAcervo.vue";
import estilos from "./estilos.css?inline";

const ciclo = singleSpaVue({
  createApp,
  appOptions: {
    render: () => h(PainelAcervo),
  },
});

// The slice owns its CSS: it enters with the mount and leaves with the unmount,
// so nothing of this slice stays behind in the shell's document.
let folhaDeEstilo: HTMLStyleElement | null = null;

function injetarEstilos(): void {
  folhaDeEstilo = document.createElement("style");
  folhaDeEstilo.dataset.estilosDe = "acervo";
  folhaDeEstilo.textContent = estilos;
  document.head.append(folhaDeEstilo);
}

function removerEstilos(): void {
  folhaDeEstilo?.remove();
  folhaDeEstilo = null;
}

type Propriedades = Parameters<typeof ciclo.mount>[0];

export const bootstrap = ciclo.bootstrap;

export async function mount(props: Propriedades) {
  injetarEstilos();
  return ciclo.mount(props);
}

export async function unmount(props: Propriedades) {
  await ciclo.unmount(props);
  removerEstilos();
}
