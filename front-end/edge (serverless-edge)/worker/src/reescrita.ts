import type { Atribuicoes } from './sorteio'

/**
 * Finds rewrite points by `data-flag`, never by CSS class, so restyling the
 * site cannot silently break an experiment.
 */
class ManipuladorFlag implements HTMLRewriterElementContentHandlers {
  constructor(private readonly atribuicoes: Atribuicoes) {}

  element(elemento: Element): void {
    const chave = elemento.getAttribute('data-flag')
    if (!chave) return

    const variante = this.atribuicoes[chave]
    if (!variante) return

    elemento.setAttribute('data-variante', variante)
  }
}

export function reescreverPagina(resposta: Response, atribuicoes: Atribuicoes): Response {
  return new HTMLRewriter().on('[data-flag]', new ManipuladorFlag(atribuicoes)).transform(resposta)
}
