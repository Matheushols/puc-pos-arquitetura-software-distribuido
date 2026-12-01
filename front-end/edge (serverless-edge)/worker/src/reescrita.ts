import type { Atribuicoes } from './sorteio'

/**
 * Finds rewrite points by `data-flag`, never by CSS class, so restyling the
 * site cannot silently break an experiment.
 */
class ManipuladorFlag implements HTMLRewriterElementContentHandlers {
  readonly flagsVistas = new Set<string>()

  constructor(private readonly atribuicoes: Atribuicoes) {}

  element(elemento: Element): void {
    const chave = elemento.getAttribute('data-flag')
    if (!chave) return

    this.flagsVistas.add(chave)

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

export interface PaginaReescrita {
  resposta: Response
  /** Resolves once the whole document has streamed, with every flag found in it. */
  flagsVistas: Promise<Set<string>>
}

export function reescreverPagina(resposta: Response, atribuicoes: Atribuicoes): PaginaReescrita {
  const manipulador = new ManipuladorFlag(atribuicoes)
  const { promise: flagsVistas, resolve } = Promise.withResolvers<Set<string>>()

  const reescrita = new HTMLRewriter()
    .on('[data-flag]', manipulador)
    .onDocument({ end: () => resolve(manipulador.flagsVistas) })

  return { resposta: reescrita.transform(resposta), flagsVistas }
}
