import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite'

const backend = 'http://localhost:8081'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    // `@/components/ui/button` and friends, as the shadcn CLI writes them (paths mirrored in tsconfig)
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  build: {
    // Spring Boot serves everything in resources/static
    outDir: '../backend/game-map/src/main/resources/static',
    emptyOutDir: true,
  },
  server: {
    // in dev, forward API and websocket calls to the backend so URLs stay relative
    proxy: {
      '/rooms': backend,
      '/play-area': backend,
      '/storm': backend,
      '/game': { target: backend, ws: true },
    },
  },
})
