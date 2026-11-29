const chaveDaPreferencia = "mirante:modo-costura";

function aplicar(ligado: boolean, interruptor: HTMLButtonElement): void {
  document.body.classList.toggle("costura", ligado);
  interruptor.setAttribute("aria-pressed", String(ligado));
}

/**
 * Reveals the seams between slices. The labels come from data attributes each
 * slice puts on its own root, so the shell shows them without knowing any slice.
 */
export function iniciarModoCostura(interruptor: HTMLButtonElement): void {
  aplicar(localStorage.getItem(chaveDaPreferencia) === "ligado", interruptor);

  interruptor.addEventListener("click", () => {
    const ligado = !document.body.classList.contains("costura");
    localStorage.setItem(chaveDaPreferencia, ligado ? "ligado" : "desligado");
    aplicar(ligado, interruptor);
  });
}
