import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  build: {
    // MapLibre alone is ~1 MB minified. It already lives in its own lazy
    // chunk, so the warning would only flag a cost that is accepted on purpose.
    chunkSizeWarningLimit: 1_100,
  },
  test: {
    environment: 'node',
    include: ['src/**/*.test.ts'],
  },
});
