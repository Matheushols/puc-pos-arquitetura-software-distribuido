import type { Context } from 'hono'
import { buscarNaOrigem } from './origem'
import type { ContextoApp } from './tipos'
import { gerarCookieVisitante, identificarVisitante } from './visitante'

function ehHtml(resposta: Response): boolean {
  return resposta.headers.get('Content-Type')?.includes('text/html') ?? false
}

export async function servirPagina(c: Context<ContextoApp>): Promise<Response> {
  const visitante = identificarVisitante(c)
  const respostaOrigem = await buscarNaOrigem(c.req.raw, c.env)
  if (!ehHtml(respostaOrigem)) return respostaOrigem

  const resposta = new Response(respostaOrigem.body, respostaOrigem)
  // The HTML is now personal: a shared cache must never hand one visitor's
  // variant to another.
  resposta.headers.set('Cache-Control', 'private, no-store')
  resposta.headers.delete('ETag')
  if (visitante.ehNovo) resposta.headers.append('Set-Cookie', gerarCookieVisitante(visitante))

  return resposta
}
