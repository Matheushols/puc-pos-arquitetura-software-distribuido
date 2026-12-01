import { Hono } from 'hono'
import { buscarNaOrigem } from './origem'
import type { ContextoApp } from './tipos'

const app = new Hono<ContextoApp>()

app.get('/saude', (c) => c.json({ status: 'ok', ambiente: c.env.AMBIENTE }))

app.all('*', (c) => buscarNaOrigem(c.req.raw, c.env))

export default app
