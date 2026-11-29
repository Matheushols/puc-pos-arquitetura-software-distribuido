import "@mirante/tokens/fontes.css";
import "@mirante/tokens/tokens.css";
import "./layout/estilos.css";
import { exibirDataDeHoje } from "./layout/barra";

const dataDeHoje = document.querySelector<HTMLTimeElement>("#data-de-hoje");

if (dataDeHoje) {
  exibirDataDeHoje(dataDeHoje);
}
