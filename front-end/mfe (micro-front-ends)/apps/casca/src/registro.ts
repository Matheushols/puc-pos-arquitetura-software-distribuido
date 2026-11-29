import { addErrorHandler, registerApplication, start } from "single-spa";
import { exibirFalhaNaRegiao } from "./layout/falha";

/** Where each slice lands in the layout. The shell knows regions, never what a slice does. */
const regioes: Record<string, string> = {
  "@mirante/acervo-front": "regiao-acervo",
  "@mirante/sismos-front": "regiao-sismos",
  "@mirante/clima-front": "regiao-clima",
};

interface MapaDeImportacao {
  imports: Record<string, string>;
}

/**
 * Read at runtime, not bundled: republishing a slice or removing it from the panel
 * only changes this file, never the shell's build.
 */
async function lerMapaDeImportacao(): Promise<MapaDeImportacao> {
  const resposta = await fetch("/mapa-de-importacao.json", { cache: "no-store" });
  if (!resposta.ok) throw new Error(`mapa de importacao respondeu ${resposta.status}`);
  return resposta.json();
}

function regiaoDo(nome: string): HTMLElement | null {
  return document.getElementById(regioes[nome] ?? "");
}

function registrarModulo(nome: string, endereco: string): void {
  const regiao = regiaoDo(nome);
  if (!regiao) return;

  registerApplication({
    name: nome,
    app: () => import(/* @vite-ignore */ endereco),
    activeWhen: () => true,
    customProps: { domElement: regiao },
  });
}

/**
 * A slice that fails to download, bootstrap or mount is marked broken by single-spa
 * and skipped; the others keep running. The shell only fills the hole it left.
 */
function isolarFalhas(): void {
  addErrorHandler((erro) => {
    console.error(`Mirante: o modulo ${erro.appOrParcelName} falhou`, erro);
    const regiao = regiaoDo(erro.appOrParcelName);
    if (regiao) exibirFalhaNaRegiao(regiao);
  });
}

export async function registrarModulos(): Promise<void> {
  isolarFalhas();
  const { imports } = await lerMapaDeImportacao();

  for (const [nome, endereco] of Object.entries(imports)) {
    if (nome in regioes) registrarModulo(nome, endereco);
  }
  start();
}
