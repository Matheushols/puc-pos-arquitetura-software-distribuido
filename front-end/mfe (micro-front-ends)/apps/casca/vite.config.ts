import { defineConfig } from "vite";

// In production nginx does this forwarding; in development the dev server does.
const encaminhamento = {
  "/api/acervo": process.env.SERVICO_ACERVO ?? "http://localhost:4201",
  "/api/sismos": process.env.SERVICO_SISMOS ?? "http://localhost:4202",
  "/api/clima": process.env.SERVICO_CLIMA ?? "http://localhost:4203",
};

export default defineConfig({
  server: { port: 4000, strictPort: true, proxy: encaminhamento },
  preview: { port: 4000, strictPort: true, proxy: encaminhamento },
});
