// Standalone entry: the slice must open on its own port, outside the shell.
import "@mirante/tokens/fontes.css";
import "@mirante/tokens/tokens.css";
import "./isolado.css";
import "./estilos.css";
import { createApp } from "vue";
import PainelAcervo from "./PainelAcervo.vue";

createApp(PainelAcervo).mount("#raiz");
