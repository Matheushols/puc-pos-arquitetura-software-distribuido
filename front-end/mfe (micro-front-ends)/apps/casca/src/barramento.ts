import { nomesDosEventos, type NomeDoEvento } from "@mirante/contratos";

/**
 * Slices mount in parallel and at different speeds, so a listener can arrive after
 * the event it wanted. The shell keeps the last payload of each contract event and
 * dispatches it again whenever a slice mounts. It never reads the payload: what an
 * event means is the slices' business, not the shell's.
 */
const ultimosValores = new Map<NomeDoEvento, unknown>();
const reapresentando = new WeakSet<Event>();

function guardar(nome: NomeDoEvento, evento: Event): void {
  if (reapresentando.has(evento) || !(evento instanceof CustomEvent)) return;
  ultimosValores.set(nome, evento.detail);
}

function reapresentarUltimosValores(): void {
  for (const [nome, detalhe] of ultimosValores) {
    const evento = new CustomEvent(nome, { detail: detalhe });
    reapresentando.add(evento);
    window.dispatchEvent(evento);
  }
}

export function iniciarBarramento(): void {
  for (const nome of nomesDosEventos) {
    window.addEventListener(nome, (evento) => guardar(nome, evento));
  }
  window.addEventListener("single-spa:app-change", reapresentarUltimosValores);
}
