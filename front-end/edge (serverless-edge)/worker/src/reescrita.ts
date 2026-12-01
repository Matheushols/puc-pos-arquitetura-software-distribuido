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
    if (removerSeOculto(elemento, variante)) return
    if (!variante) return

    elemento.setAttribute('data-variante', variante)
    substituirTexto(elemento, variante)
  }
}

/**
 * Conditional blocks declare the variant they belong to (`data-exibir-em`).
 * They fail closed: with no decision for the flag, the block is dropped, so a
 * kill switch keeps working even when the configuration cannot be read.
 */
function removerSeOculto(elemento: Element, variante: string | undefined): boolean {
  const exibirEm = elemento.getAttribute('data-exibir-em')
  if (exibirEm === null || exibirEm === variante) return false

  elemento.remove()
  return true
}

/**
 * The alternative copy lives in the page itself (`data-texto-<variante>`), so
 * the Worker swaps text without knowing anything about the product.
 */
function substituirTexto(elemento: Element, variante: string): void {
  const textoDaVariante = elemento.getAttribute(`data-texto-${variante}`)
  if (textoDaVariante === null) return

  elemento.setInnerContent(textoDaVariante)
}

export function reescreverPagina(resposta: Response, atribuicoes: Atribuicoes): Response {
  return new HTMLRewriter().on('[data-flag]', new ManipuladorFlag(atribuicoes)).transform(resposta)
}
