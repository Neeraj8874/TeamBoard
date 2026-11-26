/// <reference types="vitest/config" />
import { fileURLToPath, URL } from 'node:url';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

// Everything the browser must reach on the SPA's own origin: the API, plus the OAuth redirect and
// callback, so the provider round trip and its cookies stay first-party (ADR-0018).
const backend = process.env.TEAMBOARD_BACKEND_URL ?? 'http://localhost:8080';
const proxied = { target: backend, changeOrigin: false, xfwd: true };

export default defineConfig({
  plugins: [react()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: {
    port: 5173,
    strictPort: true,
    proxy: { '/api': proxied, '/oauth2': proxied, '/login/oauth2': proxied },
  },
  build: { sourcemap: false, target: 'es2022' },
  test: {
    include: ['src/**/*.test.{ts,tsx}'],
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    restoreMocks: true,
    css: false,
  },
});
