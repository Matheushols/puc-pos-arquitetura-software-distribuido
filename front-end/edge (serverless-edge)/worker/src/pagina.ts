import type { Context } from 'hono'
import { lerConfiguracao } from './config'
import { buscarNaOrigem } from './origem'
import { reescreverPagina } from './reescrita'
import { lerVariantesForcadas, sortearVariantes, type Atribuicoes } from './sorteio'
import type { ConfigFlags, ContextoApp } from './tipos'
import { gerarCookieVisitante, identificarVisitante } from './visitante'

function ehHtml(resposta: Response): boolean {
  return resposta.headers.get('Content-Type')?.includes('text/html') ?? false
}

/**
 * Whole-page variants are separate documents at the origin; the visitor keeps
 * the same URL and never learns that another file was served.
 */
function escolherDocumento(config: ConfigFlags, atribuicoes: Atribuicoes, caminho: string): string {
  for (const [chave, flag] of Object.entries(config.flags)) {
    const alternativo = flag.documentos?.[caminho]
    if (alternativo && atribuicoes[chave] === flag.variantes[1]) return alternativo
  }
  return caminho
}

export async function servirPagina(c: Context<ContextoApp>): Promise<Response> {
  const visitante = identificarVisitante(c)
  const config = await lerConfiguracao(c.env.CONFIG)
  const url = new URL(c.req.url)
  const atribuicoes = {
    ...sortearVariantes(config, visitante.id),
    ...lerVariantesForcadas(url.searchParams, config),
  }

  const documento = escolherDocumento(config, atribuicoes, url.pathname)
  const respostaOrigem = await buscarNaOrigem(c.req.raw, c.env, documento)
  if (!ehHtml(respostaOrigem)) return respostaOrigem

  const resposta = new Response(reescreverPagina(respostaOrigem, atribuicoes).body, respostaOrigem)
  // The HTML is now personal: a shared cache must never hand one visitor's
  // variant to another.
  resposta.headers.set('Cache-Control', 'private, no-store')
  resposta.headers.delete('ETag')
  resposta.headers.delete('Content-Length')
  if (visitante.ehNovo) resposta.headers.append('Set-Cookie', gerarCookieVisitante(visitante))

  return resposta
}
