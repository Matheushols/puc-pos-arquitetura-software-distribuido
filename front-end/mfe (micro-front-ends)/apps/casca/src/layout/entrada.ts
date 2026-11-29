/**
 * Each region fades in when its slice puts something in it, in the order the
 * slices actually arrive. Slices load independently; the motion tells that truth.
 */
export function animarChegadaDosModulos(regioes: Iterable<HTMLElement>): void {
  let ordemDeChegada = 0;

  for (const regiao of regioes) {
    const observador = new MutationObserver(() => {
      if (regiao.childElementCount === 0) return;
      regiao.style.setProperty("--ordem-de-chegada", String(ordemDeChegada++));
      regiao.classList.add("regiao-chegou");
      observador.disconnect();
    });
    observador.observe(regiao, { childList: true });
  }
}
