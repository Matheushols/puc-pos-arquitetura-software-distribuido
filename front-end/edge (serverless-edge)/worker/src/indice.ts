import { Hono } from 'hono'
import type { ContextoApp } from './tipos'

const app = new Hono<ContextoApp>()

app.get('/saude', (c) => c.json({ status: 'ok', ambiente: c.env.AMBIENTE }))

export default app
