import "@mirante/tokens/fontes.css";
import "@mirante/tokens/tokens.css";
import "./layout/estilos.css";
import { iniciarBarramento } from "./barramento";
import { exibirDataDeHoje } from "./layout/barra";
import { iniciarModoCostura } from "./layout/costura";
import { exibirFalhaGeral } from "./layout/falha";
import { animarChegadaDosModulos } from "./layout/entrada";
import { registrarModulos } from "./registro";

const dataDeHoje = document.querySelector<HTMLTimeElement>("#data-de-hoje");

const interruptorDaCostura = document.querySelector<HTMLButtonElement>("#interruptor-costura");

if (dataDeHoje) {
  exibirDataDeHoje(dataDeHoje);
}

if (interruptorDaCostura) {
  iniciarModoCostura(interruptorDaCostura);
}

animarChegadaDosModulos(document.querySelectorAll<HTMLElement>(".regiao"));

// Before registering, so no event dispatched during a mount is missed.
iniciarBarramento();

registrarModulos().catch((erro) => {
  console.error("Mirante: falha ao registrar os modulos", erro);
  const painel = document.querySelector<HTMLElement>("#painel");
  if (painel) exibirFalhaGeral(painel);
});
