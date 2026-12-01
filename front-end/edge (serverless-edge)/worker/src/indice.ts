import { Hono } from 'hono'
import { lerConfiguracao } from './config'
import { buscarNaOrigem } from './origem'
import { servirPagina } from './pagina'
import type { ContextoApp } from './tipos'

const app = new Hono<ContextoApp>()

app.get('/saude', async (c) => {
  const config = await lerConfiguracao(c.env.CONFIG)
  return c.json({ status: 'ok', ambiente: c.env.AMBIENTE, versaoConfig: config.versao })
})

app.get('*', servirPagina)

app.all('*', (c) => buscarNaOrigem(c.req.raw, c.env))

export default app
