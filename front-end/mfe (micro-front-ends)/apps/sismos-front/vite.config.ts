import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";
import pacote from "./package.json" with { type: "json" };

const servico = process.env.ENDERECO_DO_SERVICO ?? "http://localhost:4202";
const encaminhamento = { "/api/sismos": servico };

export default defineConfig({
  plugins: [react()],
  define: {
    __VERSAO__: JSON.stringify(pacote.version),
  },
  server: { port: 4102, strictPort: true, cors: true, proxy: encaminhamento },
  preview: { port: 4102, strictPort: true, cors: true, proxy: encaminhamento },
  build: {
    rolldownOptions: {
      // Two entries: the standalone page, and the module the shell loads at runtime.
      input: { index: "index.html", "sismos-front": "src/modulo.tsx" },
      // Keep the lifecycle exports, which an app build would otherwise drop as unused.
      preserveEntrySignatures: "exports-only",
      output: {
        // Stable name so the shell's import map does not change on every release.
        entryFileNames: (entrada) =>
          entrada.name === "sismos-front" ? "sismos-front.js" : "assets/[name]-[hash].js",
      },
    },
  },
});
