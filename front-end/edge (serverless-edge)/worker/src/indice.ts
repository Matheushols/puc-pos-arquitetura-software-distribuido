import { Hono } from 'hono'
import admin from './admin'
import { registrarAssinatura } from './assinatura'
import { lerConfiguracao } from './config'
import { buscarNaOrigem } from './origem'
import { servirPagina } from './pagina'
import type { ContextoApp } from './tipos'

const app = new Hono<ContextoApp>()

// Unlike the pages, the health check must surface a KV failure instead of hiding it.
app.get('/saude', async (c) => {
  try {
    const config = await lerConfiguracao(c.env.CONFIG)
    return c.json({ status: 'ok', ambiente: c.env.AMBIENTE, versaoConfig: config.versao })
  } catch {
    return c.json({ status: 'degradado', ambiente: c.env.AMBIENTE }, 503)
  }
})

app.route('/api/admin', admin)

app.get('/assinar', registrarAssinatura)

app.get('*', servirPagina)

app.all('*', (c) => buscarNaOrigem(c.req.raw, c.env))

export default app
