/** Replaces whatever a broken slice left behind with a neutral, accessible notice. */
export function exibirFalhaNaRegiao(regiao: HTMLElement): void {
  const aviso = document.createElement("div");
  aviso.className = "aviso-de-falha";
  aviso.setAttribute("role", "alert");

  const titulo = document.createElement("p");
  titulo.className = "aviso-de-falha-titulo";
  titulo.textContent = "Este módulo está indisponível agora.";

  const detalhe = document.createElement("p");
  detalhe.textContent = "O restante do painel segue funcionando. Tente recarregar mais tarde.";

  aviso.append(titulo, detalhe);
  regiao.replaceChildren(aviso);
}

/** Shown when not even the list of slices could be read. */
export function exibirFalhaGeral(painel: HTMLElement): void {
  const aviso = document.createElement("p");
  aviso.className = "aviso-de-falha aviso-de-falha-geral";
  aviso.setAttribute("role", "alert");
  aviso.textContent = "Não foi possível descobrir os módulos do painel. Tente recarregar a página.";
  painel.append(aviso);
}
