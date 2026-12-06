/// <reference types="vitest/config" />
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react()],
  server: { port: 5173, strictPort: true },
  preview: { port: 5173, strictPort: true },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    passWithNoTests: true,
    coverage: {
      provider: 'v8',
      include: ['src/**/*.{ts,tsx}'],
      exclude: ['src/main.tsx', 'src/vite-env.d.ts', 'src/api/tipos.ts', 'src/test/**', '**/*.test.{ts,tsx}'],
      reporter: ['text', 'html'],
      // Metas mínimas do desafio: o comando falha se não forem atingidas.
      thresholds: { lines: 80, branches: 70 },
    },
  },
});
