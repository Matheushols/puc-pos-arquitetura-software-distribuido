const formatoDaData = new Intl.DateTimeFormat("pt-BR", {
  day: "numeric",
  month: "long",
});

export function exibirDataDeHoje(elemento: HTMLTimeElement, hoje = new Date()): void {
  elemento.dateTime = hoje.toISOString().slice(0, 10);
  elemento.textContent = formatoDaData.format(hoje);
}
