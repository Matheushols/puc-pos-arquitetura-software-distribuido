import { searchForWorkspaceRoot } from 'vite';
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  worker: {
    format: 'es',
  },
  // The module is a local package built by wasm-pack into ../nucleo/pkg and
  // linked into node_modules. Prebundling would break the generated
  // `new URL('nucleo_bg.wasm', import.meta.url)`, and the dev server must be
  // allowed to read the linked folder.
  optimizeDeps: {
    exclude: ['nucleo'],
  },
  server: {
    fs: {
      allow: [searchForWorkspaceRoot(process.cwd()), '../nucleo/pkg'],
    },
  },
  test: {
    environment: 'node',
    include: ['src/**/*.test.ts'],
  },
});
