import "@mirante/tokens/fontes.css";
import "@mirante/tokens/tokens.css";
import "./layout/estilos.css";
import { exibirDataDeHoje } from "./layout/barra";
import { registrarModulos } from "./registro";

const dataDeHoje = document.querySelector<HTMLTimeElement>("#data-de-hoje");

if (dataDeHoje) {
  exibirDataDeHoje(dataDeHoje);
}

registrarModulos().catch((erro) => console.error("Mirante: falha ao registrar os modulos", erro));
