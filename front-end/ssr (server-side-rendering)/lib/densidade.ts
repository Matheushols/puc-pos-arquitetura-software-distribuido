/*
 * Grid density preference, stored in the browser. It is a visual preference that
 * the server never needs, so it does not belong in the URL or in a cookie.
 */

export type Densidade = "confortavel" | "compacta";

export const DENSIDADE_PADRAO: Densidade = "confortavel";

const CHAVE_ARMAZENAMENTO = "acervo:densidade";

const EVENTO_MUDANCA = "acervo:densidade";

function ehDensidade(valor: string | null): valor is Densidade {
  return valor === "confortavel" || valor === "compacta";
}

export function lerDensidade(): Densidade {
  try {
    const salva = window.localStorage.getItem(CHAVE_ARMAZENAMENTO);

    return ehDensidade(salva) ? salva : DENSIDADE_PADRAO;
  } catch {
    // Storage may be blocked (private mode, strict settings); the default still works.
    return DENSIDADE_PADRAO;
  }
}

export function gravarDensidade(densidade: Densidade): void {
  try {
    window.localStorage.setItem(CHAVE_ARMAZENAMENTO, densidade);
  } catch {
    // Without storage the choice simply does not survive a reload.
  }

  window.dispatchEvent(new Event(EVENTO_MUDANCA));
}

// Listens to this tab's changes and to other tabs through the storage event.
export function assinarDensidade(aoMudar: () => void): () => void {
  window.addEventListener(EVENTO_MUDANCA, aoMudar);
  window.addEventListener("storage", aoMudar);

  return () => {
    window.removeEventListener(EVENTO_MUDANCA, aoMudar);
    window.removeEventListener("storage", aoMudar);
  };
}
